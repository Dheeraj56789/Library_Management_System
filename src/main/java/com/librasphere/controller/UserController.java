package com.librasphere.controller;

import com.librasphere.dto.PagedResponse;
import com.librasphere.dto.UserDtos;
import com.librasphere.entity.enums.RoleName;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Users", description = "Admin user & librarian account management")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public PagedResponse<UserDtos.UserSummaryResponse> listUsers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) RoleName role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return userService.searchUsers(search, role, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/{id}")
    public UserDtos.UserSummaryResponse getUser(@PathVariable Long id) {
        return userService.getUser(id);
    }

    @PostMapping
    public ResponseEntity<UserDtos.UserSummaryResponse> createUser(@Valid @RequestBody UserDtos.CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.createUser(request, SecurityUtils.requireCurrentUser()));
    }

    @PutMapping("/{id}")
    public UserDtos.UserSummaryResponse updateUser(@PathVariable Long id,
                                                   @Valid @RequestBody UserDtos.UpdateUserRequest request) {
        return userService.updateUser(id, request, SecurityUtils.requireCurrentUser());
    }
}
