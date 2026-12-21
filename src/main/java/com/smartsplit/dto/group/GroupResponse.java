package com.smartsplit.dto.group;

import java.time.Instant;
import java.util.List;

public record GroupResponse(
        Long id,
        String name,
        String description,
        String currency,
        Long createdBy,
        Instant createdAt,
        List<MemberResponse> members
) {
}
