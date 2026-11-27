package com.shyam0880.UserService.service;

import com.shyam0880.UserService.dto.UserRequestDto;
import com.shyam0880.UserService.dto.UserResponse;
import com.shyam0880.UserService.entity.User;

import java.math.BigDecimal;
import java.util.List;

public interface UserService {

    List<User> getAllUser();

    User getUserById(Long id);

    boolean existById(Long id);

    User createUser(UserRequestDto user);

    User updateUser(Long id, UserRequestDto updatedUser);

    void deleteUser(Long id);

    UserResponse mapToResponse(User user);

    boolean deductBalanceIfSufficient(Long id, BigDecimal amount);

    User addToBalance(Long userId, BigDecimal amount);
}
