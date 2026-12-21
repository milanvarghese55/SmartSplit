package com.smartsplit.dto.group;

import java.time.Instant;

public record MemberResponse(
        Long userId,
        String email,
        String displayName,
        Instant joinedAt
) {
}
