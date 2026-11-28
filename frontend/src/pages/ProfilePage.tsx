import { zodResolver } from "@hookform/resolvers/zod";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import axios from "axios";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { Link } from "react-router-dom";
import { z } from "zod";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { PageSkeleton } from "@/components/ui/Skeleton";
import { api, getApiErrorMessage } from "@/lib/api";
import { useAuthStore } from "@/stores/authStore";
import type { UserResponse } from "@/types/auth";

const fields = z.object({
  fullName: z.string().trim().min(1, "Enter your full name").max(120),
  timezone: z.string().trim().min(1, "Enter your time zone").max(60),
  selected: z.array(z.string()).max(20),
  academicLevel: z.string().max(100),
  learningInterests: z.string().max(1000),
  learningPreferences: z.string().max(1000),
  professionalBio: z.string().trim().max(3000),
  qualifications: z.string().trim().max(2000),
  yearsExperience: z.string(),
  areasOfExpertise: z.string().max(1500),
  languages: z.string().trim().max(500),
  hourlyRatePaise: z.string(),
});
type Values = z.infer<typeof fields>;
type Subject = { id: string; name: string };
type Profile = Partial<Omit<Values, "yearsExperience" | "hourlyRatePaise">> & {
  avatarUrl: string | null;
  yearsExperience?: number;
  hourlyRatePaise?: number;
  subjects?: Subject[];
  preferredSubjects?: Subject[];
};
const avatarPath = "/profiles/me/avatar";

export default function ProfilePage() {
  const user = useAuthStore((state) => state.user);
  return user ? <ProfileWorkspace key={user.id} user={user} /> : null;
}

function ProfileWorkspace({ user }: { user: UserResponse }) {
  const path = user.role === "TUTOR" ? "/profiles/tutor/me" : "/profiles/student/me";
  const profileKey = ["profile", user.id, user.role];
  const profile = useQuery({
    queryKey: profileKey,
    queryFn: async () => {
      try {
        return (await api.get<Profile>(path)).data;
      } catch (error) {
        if (axios.isAxiosError(error) && error.response?.status === 404) return null;
        throw error;
      }
    },
  });
  const subjects = useQuery({
    queryKey: ["subjects"],
    queryFn: async () => (await api.get<Subject[]>("/subjects")).data,
  });
  if (profile.isPending || subjects.isPending) return <PageSkeleton />;
  if (profile.isError || subjects.isError) {
    return <section className="mx-auto max-w-3xl px-4 py-12">
      <h1 className="text-2xl font-bold">Your profile</h1>
      <p role="alert" className="my-4">We couldn’t load your profile or subjects.</p>
      <Button onClick={() => { void profile.refetch(); void subjects.refetch(); }}>Try again</Button>
    </section>;
  }
  return <ProfileEditor user={user} profile={profile.data} subjects={subjects.data} path={path} />;
}

function defaults(profile: Profile | null): Values {
  return {
    fullName: profile?.fullName ?? "",
    timezone: profile?.timezone ?? Intl.DateTimeFormat().resolvedOptions().timeZone ?? "UTC",
    selected: (profile?.subjects ?? profile?.preferredSubjects ?? []).map((subject) => subject.id),
    academicLevel: profile?.academicLevel ?? "",
    learningInterests: profile?.learningInterests ?? "",
    learningPreferences: profile?.learningPreferences ?? "",
    professionalBio: profile?.professionalBio ?? "",
    qualifications: profile?.qualifications ?? "",
    yearsExperience: String(profile?.yearsExperience ?? ""),
    areasOfExpertise: profile?.areasOfExpertise ?? "",
    languages: profile?.languages ?? "",
    hourlyRatePaise: profile?.hourlyRatePaise == null ? "" : (profile.hourlyRatePaise / 100).toFixed(2),
  };
}

function ProfileEditor({ user, profile, subjects, path }: {
  user: UserResponse; profile: Profile | null; subjects: Subject[]; path: string;
}) {
  const tutor = user.role === "TUTOR";
  const client = useQueryClient();
  const schema = fields.superRefine((values, context) => {
    if (!tutor) return;
    const issue = (path: keyof Values, message: string) => context.addIssue({ code: "custom", path: [path], message });
    if (values.professionalBio.length < 40) issue("professionalBio", "Write at least 40 characters");
    if (!values.qualifications) issue("qualifications", "Enter your qualifications");
    if (!values.languages) issue("languages", "Enter at least one language");
    if (!/^\d+$/.test(values.yearsExperience) || Number(values.yearsExperience) > 80) issue("yearsExperience", "Enter a whole number from 0 to 80");
    if (!/^\d+(\.\d{1,2})?$/.test(values.hourlyRatePaise) || Number(values.hourlyRatePaise) < 1 || Number(values.hourlyRatePaise) > 100000) {
      issue("hourlyRatePaise", "Enter a rate from ₹1 to ₹100,000 with up to two decimal places");
    }
    if (!values.selected.length) issue("selected", "Choose at least one subject");
  });
  const { register, handleSubmit, reset, setValue, formState: { errors }, watch } = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: defaults(profile),
  });
  const selected = watch("selected");
  const save = useMutation({
    mutationFn: async (values: Values) => {
      const { fullName, timezone, selected } = values;
      const details = tutor ? {
        professionalBio: values.professionalBio, qualifications: values.qualifications,
        yearsExperience: Number(values.yearsExperience), areasOfExpertise: values.areasOfExpertise,
        languages: values.languages, hourlyRatePaise: Math.round(Number(values.hourlyRatePaise) * 100),
        subjectIds: selected,
      } : {
        academicLevel: values.academicLevel, learningInterests: values.learningInterests,
        learningPreferences: values.learningPreferences, preferredSubjectIds: selected,
      };
      return (await api.put<Profile>(path, { fullName, timezone, ...details })).data;
    },
    onSuccess: (saved) => {
      client.setQueryData(["profile", user.id, user.role], saved);
      reset(defaults(saved));
    },
  });
  const input = (name: keyof Values, label: string, options: { maxLength?: number; inputMode?: "decimal" | "numeric" } = {}) => (
    <Input id={name} label={label} {...options} error={errors[name]?.message}
      aria-invalid={Boolean(errors[name])} aria-describedby={errors[name] ? `${name}-error` : undefined}
      {...register(name)} />
  );
  const textarea = (name: keyof Values, label: string, maxLength: number) => (
    <div className="space-y-2 text-sm font-medium">
      <label htmlFor={name}>{label}</label>
      <textarea id={name} rows={3} maxLength={maxLength} {...register(name)} aria-invalid={Boolean(errors[name])}
        aria-describedby={errors[name] ? `${name}-error` : undefined}
        className="block w-full rounded-lg border border-border-default p-3 font-normal focus-visible:outline-2 focus-visible:outline-brand-primary" />
      {errors[name] && <span className="block text-red-700" id={`${name}-error`}>{errors[name]?.message}</span>}
    </div>
  );
  return (
    <div className="bg-surface-cream px-4 py-8 sm:px-6 sm:py-12">
      <div className="mx-auto max-w-5xl">
        <Link to="/dashboard" className="text-sm font-semibold text-navy-900 underline underline-offset-4">Back to dashboard</Link>
        <h1 className="mb-6 mt-3 text-3xl font-bold text-navy-900 sm:text-4xl">{tutor ? "Tutor profile" : "Student profile"}</h1>
        <div className="grid items-start gap-5 md:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]">
          <AvatarEditor user={user} profile={profile} saving={save.isPending} />
          <form noValidate onSubmit={handleSubmit((values) => save.mutate(values), () => save.reset())} className="min-w-0 rounded-2xl bg-white p-5 shadow-card sm:p-8">
            <fieldset disabled={save.isPending} className="min-w-0 space-y-5">
              <legend className="mb-4 text-lg font-semibold text-navy-900">Profile details</legend>
              <div className="grid gap-4 sm:grid-cols-2">
                {input("fullName", "Full name", { maxLength: 120 })}
                <Input id="account-email" label="Account email" value={user.email} readOnly />
              </div>
              {input("timezone", "Time zone (e.g. Asia/Kolkata)", { maxLength: 60 })}
              {tutor ? <>
                {textarea("professionalBio", "Professional biography", 3000)}
                {textarea("qualifications", "Qualifications", 2000)}
                <div className="grid gap-4 sm:grid-cols-2">
                  {input("yearsExperience", "Years of experience", { inputMode: "numeric" })}
                  {input("hourlyRatePaise", "Hourly rate (₹)", { inputMode: "decimal" })}
                </div>
                {input("languages", "Languages", { maxLength: 500 })}
                {textarea("areasOfExpertise", "Areas of expertise (optional)", 1500)}
              </> : <>
                {input("academicLevel", "Academic level (optional)", { maxLength: 100 })}
                {textarea("learningInterests", "Learning interests (optional)", 1000)}
                {textarea("learningPreferences", "Learning preferences (optional)", 1000)}
              </>}
              <fieldset aria-describedby={errors.selected ? "subjects-error" : undefined}>
                <legend className="mb-2 text-sm font-semibold">{tutor ? "Subjects taught" : "Preferred subjects (optional)"}</legend>
                {subjects.length ? <div className="flex flex-wrap gap-2">{subjects.map((subject) => (
                  <label key={subject.id} className="flex items-center gap-2 rounded-lg border border-border-default px-3 py-2 text-sm">
                    <input type="checkbox" checked={selected.includes(subject.id)} className="accent-navy-900"
                      onChange={(event) => setValue("selected", event.target.checked
                        ? [...selected, subject.id]
                        : selected.filter((id) => id !== subject.id), { shouldDirty: true, shouldValidate: true })} />
                    {subject.name}
                  </label>
                ))}</div> : <p className="text-sm">No subjects are currently available.</p>}
                {errors.selected && <p id="subjects-error" className="mt-2 text-sm text-red-700">{errors.selected.message}</p>}
              </fieldset>
              <Button type="submit" disabled={tutor && !subjects.length}>{save.isPending ? "Saving…" : "Save profile"}</Button>
            </fieldset>
            {save.isError && <p role="alert" className="mt-3 text-sm text-red-700">{getApiErrorMessage(save.error, "Couldn’t save your profile. Try again.")}</p>}
            {save.isSuccess && <p role="status" className="mt-3 text-sm text-emerald-800">Profile saved.</p>}
          </form>
        </div>
      </div>
    </div>
  );
}

function AvatarEditor({ user, profile, saving }: { user: UserResponse; profile: Profile | null; saving: boolean }) {
  const client = useQueryClient();
  const key = ["profile-avatar", user.id];
  const [photo, setPhoto] = useState<string>();
  const [file, setFile] = useState<File>();
  const [fileInputVersion, setFileInputVersion] = useState(0);
  const avatar = useQuery({
    queryKey: key,
    queryFn: async () => (await api.get<Blob>(avatarPath, { responseType: "blob" })).data,
    enabled: Boolean(profile?.avatarUrl),
  });
  useEffect(() => {
    if (!avatar.data) return;
    const url = URL.createObjectURL(avatar.data);
    setPhoto(url);
    return () => URL.revokeObjectURL(url);
  }, [avatar.data]);
  const upload = useMutation({
    mutationFn: async (selected: File) => {
      if (!/^(image\/jpeg|image\/png)$/.test(selected.type) || !selected.size || selected.size > 5 * 1024 * 1024) {
        throw new Error("Choose a JPEG or PNG image up to 5 MB.");
      }
      const data = new FormData();
      data.append("file", selected);
      await api.post(avatarPath, data, { headers: { "Content-Type": "multipart/form-data" } });
    },
    onSuccess: async () => {
      setFile(undefined);
      setFileInputVersion((version) => version + 1);
      client.setQueryData<Profile>(["profile", user.id, user.role], (current) =>
        current && { ...current, avatarUrl: avatarPath });
      await client.invalidateQueries({ queryKey: key });
    },
  });
  return (
    <section className="min-w-0 rounded-2xl bg-white p-5 shadow-card sm:p-6">
      <h2 className="text-lg font-semibold text-navy-900">Profile photo</h2>
      <div className="my-4 grid size-20 place-items-center overflow-hidden rounded-full bg-brand-tint text-2xl font-bold text-navy-900">
        {photo ? <img src={photo} alt="Your profile photo" className="size-full object-cover" /> : (profile?.fullName ?? user.username).charAt(0).toUpperCase()}
      </div>
      {profile?.avatarUrl && avatar.isPending && <p role="status" className="mb-3 text-sm">Loading photo…</p>}
      {profile?.avatarUrl && avatar.isError && <button type="button" onClick={() => void avatar.refetch()} className="mb-3 block text-sm underline">Retry loading photo</button>}
      {profile ? <form onSubmit={(event) => { event.preventDefault(); if (file) upload.mutate(file); }} className="space-y-3">
        <label htmlFor="profile-photo" className="block text-sm">JPEG or PNG, up to 5 MB.</label>
        <input id="profile-photo" key={fileInputVersion} type="file" accept="image/png,image/jpeg"
          disabled={upload.isPending || saving} onChange={(event) => { upload.reset(); setFile(event.target.files?.[0]); }}
          className="block w-full text-sm file:mr-2 file:rounded-lg file:border-0 file:bg-surface-cream file:px-3 file:py-2" />
        <Button type="submit" variant="secondary" disabled={!file || upload.isPending || saving}>{upload.isPending ? "Uploading…" : "Upload photo"}</Button>
        {upload.isSuccess && <p role="status" className="text-sm text-emerald-800">Photo updated.</p>}
        {upload.isError && <p role="alert" className="text-sm text-red-700">{axios.isAxiosError(upload.error)
          ? getApiErrorMessage(upload.error, "Couldn’t upload your photo. Try again.") : upload.error.message}</p>}
      </form> : <p className="text-sm text-text-secondary">Save your profile to upload a photo.</p>}
    </section>
  );
}
