
package com.example.purchase.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AppUser(
        UUID id,
        String username,
        String password,
        String role,
        OffsetDateTime createdAt
) {
}
