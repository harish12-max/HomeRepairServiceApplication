package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial update DTO for RepairRequest.
 * Omitted fields and explicit JSON nulls both deserialize to null and are treated as no-op
 * (the existing persisted value is preserved).
 */
public record RepairRequestPatchRequest(
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description,

        List<@NotBlank(message = "Tag must not be blank") @Size(max = 64, message = "Tag must be at most 64 characters") String> tags,

        @Positive(message = "Owner ID must be positive")
        Long ownerId
) {
}
