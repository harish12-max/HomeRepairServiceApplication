package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.RepairRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestPatchRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestReplaceRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final CustomerProfileRepository customerProfileRepository;

    public RepairRequestService(
            RepairRequestRepository repairRequestRepository,
            CustomerProfileRepository customerProfileRepository
    ) {
        this.repairRequestRepository = repairRequestRepository;
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public RepairRequestResponse create(RepairRequestCreateRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        String title = normalizeRequiredText(request.title(), "Title");
        String description = normalizeRequiredText(request.description(), "Description");
        Set<String> tags = normalizeTags(request.tags());
        CustomerProfile owner = getOwnerOrThrow(request.ownerId());

        RepairRequest repairRequest = new RepairRequest(title, description, tags, owner);
        RepairRequest saved = repairRequestRepository.saveAndFlush(repairRequest);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findAll() {
        return repairRequestRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse findById(Long id) {
        RepairRequest repairRequest = getRepairRequestOrThrow(id);
        return toResponse(repairRequest);
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }
        if (request.tags() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tags must be provided for full replacement");
        }

        RepairRequest existing = getRepairRequestOrThrow(id);

        String title = normalizeRequiredText(request.title(), "Title");
        String description = normalizeRequiredText(request.description(), "Description");
        Set<String> tags = normalizeTags(request.tags());
        CustomerProfile owner = getOwnerOrThrow(request.ownerId());

        existing.setTitle(title);
        existing.setDescription(description);
        existing.setTags(tags);
        existing.setOwner(owner);

        RepairRequest saved = repairRequestRepository.saveAndFlush(existing);
        return toResponse(saved);
    }

    @Transactional
    public RepairRequestResponse patch(Long id, RepairRequestPatchRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        RepairRequest existing = getRepairRequestOrThrow(id);

        // Omitted fields and explicit JSON nulls both arrive as null and preserve existing values.
        if (request.title() != null) {
            existing.setTitle(normalizeRequiredText(request.title(), "Title"));
        }

        if (request.description() != null) {
            existing.setDescription(normalizeRequiredText(request.description(), "Description"));
        }

        if (request.tags() != null) {
            existing.setTags(normalizeTags(request.tags()));
        }

        if (request.ownerId() != null) {
            existing.setOwner(getOwnerOrThrow(request.ownerId()));
        }

        RepairRequest saved = repairRequestRepository.saveAndFlush(existing);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> searchByTag(String tag) {
        String normalizedTag = normalizeRequiredText(tag, "Tag");
        return repairRequestRepository.findDistinctByTag(normalizedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findByOwnerId(Long ownerId) {
        if (ownerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner ID must not be null");
        }
        if (!customerProfileRepository.existsById(ownerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "CustomerProfile not found with id: " + ownerId
            );
        }
        return repairRequestRepository.findByOwner_Id(ownerId).stream()
                .map(this::toResponse)
                .toList();
    }

    private RepairRequest getRepairRequestOrThrow(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Listing ID must not be null");
        }
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "RepairRequest not found with id: " + id
                ));
    }

    private CustomerProfile getOwnerOrThrow(Long ownerId) {
        if (ownerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner ID is required");
        }
        return customerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "CustomerProfile not found with id: " + ownerId
                ));
    }

    private String normalizeRequiredText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
        }
        return value.trim();
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        Set<String> normalized = new LinkedHashSet<>();
        if (rawTags == null) {
            return normalized;
        }
        Set<String> seenLower = new HashSet<>();
        for (String tag : rawTags) {
            String trimmed = normalizeRequiredText(tag, "Tag");
            if (trimmed.length() > 64) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag must be at most 64 characters");
            }
            if (seenLower.add(trimmed.toLowerCase(Locale.ROOT))) {
                normalized.add(trimmed);
            }
        }
        return normalized;
    }

    private RepairRequestResponse toResponse(RepairRequest repairRequest) {
        return new RepairRequestResponse(
                repairRequest.getId(),
                repairRequest.getTitle(),
                repairRequest.getDescription(),
                List.copyOf(repairRequest.getTags()),
                repairRequest.getOwner().getId()
        );
    }
}
