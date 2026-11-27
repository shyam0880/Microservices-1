package com.shyam0880.UserService.controller;

import com.shyam0880.UserService.dto.AmountRequest;
import com.shyam0880.UserService.dto.UserRequestDto;
import com.shyam0880.UserService.dto.UserResponse;
import com.shyam0880.UserService.entity.User;
import com.shyam0880.UserService.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        List<UserResponse> users = userService.getAllUser().stream()
                .map(userService::mapToResponse)
                .toList();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUserById(@PathVariable Long id) {
        User user = userService.getUserById(id);
        return ResponseEntity.status(HttpStatus.OK).body(userService.mapToResponse(user));
    }

    @GetMapping("/{id}/exists")
    public ResponseEntity<Boolean> existsById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.existById(id));
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@RequestBody UserRequestDto user) {
        User savedUser = userService.createUser(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.mapToResponse(savedUser));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id, @RequestBody UserRequestDto user) {
        User updatedUser = userService.updateUser(id, user);
        return ResponseEntity.status(HttpStatus.OK).body(userService.mapToResponse(updatedUser));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok("User with user id " + id + " deleted successfully");
    }

    @PatchMapping("/{id}/deduct")
    public ResponseEntity<Boolean> deductBalance(@PathVariable Long id, @RequestParam BigDecimal amount) {
        boolean success = userService.deductBalanceIfSufficient(id, amount);
        return ResponseEntity.ok(success);
    }

    @PostMapping("/{id}/balance/add")
    public ResponseEntity<UserResponse> addBalance(@PathVariable Long id, @RequestBody AmountRequest request) {
        User updated = userService.addToBalance(id, request.getAmount());
        return ResponseEntity.ok(userService.mapToResponse(updated));
    }
}
