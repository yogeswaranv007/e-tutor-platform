package com.etutor.discovery;

import com.etutor.common.exception.BadRequestException;
import com.etutor.common.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

@Repository
class TutorDirectory {
    enum Sort {
        NAME("lower(p.full_name)", false), PRICE_ASC("p.hourly_rate_paise", false),
        PRICE_DESC("p.hourly_rate_paise", true), EXPERIENCE("p.years_experience", true);
        final String field;
        final boolean descending;
        Sort(String field, boolean descending) { this.field = field; this.descending = descending; }
    }

    record Filters(String q, UUID subject, String language, Integer minPrice, Integer maxPrice,
                   Integer minExperience, Sort sort, String cursor, int limit) {}
    record Subject(UUID id, String name) {}
    record Card(UUID id, String fullName, String languages, int hourlyRatePaise, int yearsExperience,
                List<Subject> subjects) {}
    record Detail(Card tutor, String professionalBio, String qualifications, String areasOfExpertise, String timezone) {}
    record Page(List<Card> tutors, String nextCursor) {}

    private static final String ACTIVE = """
             FROM tutor_profiles p JOIN users u ON u.id = p.user_id
             WHERE u.enabled AND u.role = 'TUTOR'
            """;
    private static final String COLUMNS = "p.id, p.user_id, p.full_name, p.languages, p.hourly_rate_paise, p.years_experience";
    private final JdbcClient sql;

    TutorDirectory(JdbcClient sql) { this.sql = sql; }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page search(Filters filters) {
        validate(filters);
        Sort sort = filters.sort();
        var query = new StringBuilder("SELECT " + COLUMNS + ", " + sort.field + " AS sort_key" + ACTIVE);
        Map<String, Object> params = new LinkedHashMap<>();
        if (!filters.q().isBlank()) {
            query.append("""
                     AND (p.search_document @@ websearch_to_tsquery('english', :q)
                       OR lower(p.full_name) LIKE :name ESCAPE '!'
                       OR EXISTS (SELECT 1 FROM tutor_subjects ts JOIN subjects s ON s.id = ts.subject_id
                                  WHERE ts.tutor_profile_id = p.id AND s.active AND lower(s.name) LIKE :name ESCAPE '!'))
                    """);
            params.put("q", filters.q().strip());
            params.put("name", like(filters.q()));
        }
        filter(query, params, filters.subject(), "subject", """
                 AND EXISTS (SELECT 1 FROM tutor_subjects ts JOIN subjects s ON s.id = ts.subject_id
                             WHERE ts.tutor_profile_id = p.id AND s.active AND s.id = :subject)
                """);
        if (!filters.language().isBlank()) {
            filter(query, params, like(filters.language()), "language", " AND lower(p.languages) LIKE :language ESCAPE '!'");
        }
        filter(query, params, filters.minPrice(), "minPrice", " AND p.hourly_rate_paise >= :minPrice");
        filter(query, params, filters.maxPrice(), "maxPrice", " AND p.hourly_rate_paise <= :maxPrice");
        filter(query, params, filters.minExperience(), "experience", " AND p.years_experience >= :experience");
        if (filters.cursor() != null) {
            var cursor = decode(filters.cursor(), sort);
            query.append(" AND (").append(sort.field).append(", p.id)")
                    .append(sort.descending ? " < " : " > ").append("(:sortKey, :lastId)");
            params.put("sortKey", cursor.key());
            params.put("lastId", cursor.id());
        }
        String direction = sort.descending ? " DESC" : " ASC";
        query.append(" ORDER BY ").append(sort.field).append(direction).append(", p.id").append(direction)
                .append(" LIMIT :limit");
        params.put("limit", filters.limit() + 1);
        var rows = sql.sql(query.toString()).params(params).query((r, i) -> row(r, r.getObject("sort_key"))).list();
        boolean more = rows.size() > filters.limit();
        rows = rows.subList(0, Math.min(rows.size(), filters.limit()));
        var subjects = subjects(rows.stream().map(Row::profileId).toList());
        return new Page(rows.stream().map(row -> row.card(subjects)).toList(),
                more ? encode(sort, rows.getLast()) : null);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Detail detail(UUID tutor) {
        return sql.sql("SELECT " + COLUMNS + ", p.professional_bio, p.qualifications, p.areas_of_expertise, p.timezone"
                        + ACTIVE + " AND p.user_id = ?")
                .param(tutor).query((r, i) -> new DetailRow(row(r, null), r.getString(7), r.getString(8),
                        r.getString(9), r.getString(10))).optional()
                .map(result -> new Detail(result.row().card(subjects(List.of(result.row().profileId()))),
                        result.bio(), result.qualifications(), result.expertise(), result.timezone()))
                .orElseThrow(() -> new ResourceNotFoundException("Tutor profile not found"));
    }

    private Map<UUID, List<Subject>> subjects(List<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        var mapping = new HashMap<UUID, List<Subject>>();
        sql.sql("""
                SELECT ts.tutor_profile_id, s.id, s.name FROM tutor_subjects ts JOIN subjects s ON s.id = ts.subject_id
                WHERE ts.tutor_profile_id IN (:ids) AND s.active ORDER BY s.name
                """).param("ids", ids).query(r -> {
            while (r.next()) mapping.computeIfAbsent(r.getObject(1, UUID.class), ignored -> new ArrayList<>())
                    .add(new Subject(r.getObject(2, UUID.class), r.getString(3)));
            return mapping;
        });
        return mapping;
    }

    private static Row row(ResultSet r, Object key) throws SQLException {
        return new Row(r.getObject(1, UUID.class), r.getObject(2, UUID.class), r.getString(3),
                r.getString(4), r.getInt(5), r.getInt(6), key);
    }

    private static void filter(StringBuilder query, Map<String, Object> params, Object value, String name, String clause) {
        if (value != null) {
            query.append(clause);
            params.put(name, value);
        }
    }

    private static String like(String value) {
        return "%" + value.strip().toLowerCase(Locale.ROOT).replace("!", "!!")
                .replace("%", "!%").replace("_", "!_") + "%";
    }

    private static void validate(Filters f) {
        if (f.limit() < 1 || f.limit() > 48 || f.q().length() > 120 || f.language().length() > 100
                || (f.minPrice() != null && f.minPrice() < 0)
                || (f.maxPrice() != null && (f.maxPrice() < 0 || f.minPrice() != null && f.minPrice() > f.maxPrice()))
                || (f.minExperience() != null && (f.minExperience() < 0 || f.minExperience() > 80))) {
            throw new BadRequestException("Invalid tutor search filters");
        }
    }

    private static String encode(Sort sort, Row row) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                (sort.name() + "\n" + row.profileId() + "\n" + row.key()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static Cursor decode(String token, Sort sort) {
        try {
            if (token.length() > 900) throw new IllegalArgumentException();
            var parts = new String(Base64.getUrlDecoder().decode(token), java.nio.charset.StandardCharsets.UTF_8).split("\n", 3);
            if (parts.length != 3 || !parts[0].equals(sort.name())) throw new IllegalArgumentException();
            return new Cursor(UUID.fromString(parts[1]), sort == Sort.NAME ? parts[2] : Integer.valueOf(parts[2]));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid tutor search cursor");
        }
    }

    private record Cursor(UUID id, Object key) {}
    private record Row(UUID profileId, UUID tutor, String name, String languages, int rate, int experience, Object key) {
        Card card(Map<UUID, List<Subject>> subjects) {
            return new Card(tutor, name, languages, rate, experience, subjects.getOrDefault(profileId, List.of()));
        }
    }
    private record DetailRow(Row row, String bio, String qualifications, String expertise, String timezone) {}
}
