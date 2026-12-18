package com.nuhmercado.api.user.web;

import com.nuhmercado.api.shared.config.OpenApiConfig;
import com.nuhmercado.api.shared.security.AuthenticatedUser;
import com.nuhmercado.api.user.dto.UpdateUserProfileRequest;
import com.nuhmercado.api.user.dto.UserProfileResponse;
import com.nuhmercado.api.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users", description = "Consulta e atualização do perfil e preferências do usuário autenticado")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @Operation(summary = "Retorna o perfil e as preferências do usuário autenticado")
    public ResponseEntity<UserProfileResponse> getMe(@AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return ResponseEntity.ok(userService.getProfile(authenticatedUser.id()));
    }

    @PatchMapping("/me")
    @Operation(summary = "Atualiza nome e preferências padrão do usuário autenticado")
    public ResponseEntity<UserProfileResponse> updateMe(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Valid @RequestBody UpdateUserProfileRequest request
    ) {
        return ResponseEntity.ok(userService.updateProfile(authenticatedUser.id(), request));
    }
}
