package edu.sst.homerepairservicehub.dto;

import java.util.List;

public record RepairRequestResponse(
        Long id,
        String title,
        String description,
        List<String> tags,
        Long ownerId
) {
}
