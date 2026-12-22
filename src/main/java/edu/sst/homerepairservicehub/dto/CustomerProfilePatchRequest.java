package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial update DTO for CustomerProfile.
 * Omitted fields and explicit JSON nulls both deserialize to null and are treated as no-op
 * (the existing persisted value is preserved).
 */
public record CustomerProfilePatchRequest(
        @Size(max = 120, message = "Name must be at most 120 characters")
        String name,

        @Email(message = "Email must be a valid email address")
        @Size(max = 254, message = "Email must be at most 254 characters")
        String email,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        List<@NotBlank(message = "Tag must not be blank") @Size(max = 64, message = "Tag must be at most 64 characters") String> tags
) {
}
