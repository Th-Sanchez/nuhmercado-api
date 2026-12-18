package com.nuhmercado.api.shared.security;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String email) {
}
