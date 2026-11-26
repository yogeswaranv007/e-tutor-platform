package com.etutor.user.mapper;

import com.etutor.user.User;
import com.etutor.user.dto.UserResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

    UserResponse toResponse(User user);
}
