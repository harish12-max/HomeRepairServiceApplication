package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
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
public class CustomerProfileService {

    private final CustomerProfileRepository customerProfileRepository;

    public CustomerProfileService(CustomerProfileRepository customerProfileRepository) {
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public CustomerProfileResponse create(CustomerProfileCreateRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        String name = normalizeRequiredText(request.name(), "Name");
        String email = normalizeEmail(request.email());
        String description = normalizeRequiredText(request.description(), "Description");
        Set<String> tags = normalizeTags(request.tags());

        ensureEmailAvailable(email, null);

        CustomerProfile profile = new CustomerProfile(name, email, description, tags);
        CustomerProfile saved = saveProfile(profile, email);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> findAll() {
        return customerProfileRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse findById(Long id) {
        CustomerProfile profile = getProfileOrThrow(id);
        return toResponse(profile);
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }
        if (request.tags() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tags must be provided for full replacement");
        }

        CustomerProfile existing = getProfileOrThrow(id);

        String name = normalizeRequiredText(request.name(), "Name");
        String email = normalizeEmail(request.email());
        String description = normalizeRequiredText(request.description(), "Description");
        Set<String> tags = normalizeTags(request.tags());

        ensureEmailAvailable(email, existing.getId());

        existing.setName(name);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        CustomerProfile saved = saveProfile(existing, email);
        return toResponse(saved);
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body must not be null");
        }

        CustomerProfile existing = getProfileOrThrow(id);

        // Omitted fields and explicit JSON nulls both arrive as null and preserve existing values.
        if (request.name() != null) {
            existing.setName(normalizeRequiredText(request.name(), "Name"));
        }

        String updatedEmail = existing.getEmail();
        if (request.email() != null) {
            updatedEmail = normalizeEmail(request.email());
            ensureEmailAvailable(updatedEmail, existing.getId());
            existing.setEmail(updatedEmail);
        }

        if (request.description() != null) {
            existing.setDescription(normalizeRequiredText(request.description(), "Description"));
        }

        if (request.tags() != null) {
            existing.setTags(normalizeTags(request.tags()));
        }

        CustomerProfile saved = saveProfile(existing, updatedEmail);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> searchByTag(String tag) {
        String normalizedTag = normalizeRequiredText(tag, "Tag");
        return customerProfileRepository.findDistinctByTag(normalizedTag).stream()
                .map(this::toResponse)
                .toList();
    }

    private CustomerProfile getProfileOrThrow(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Profile ID must not be null");
        }
        return customerProfileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "CustomerProfile not found with id: " + id
                ));
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        customerProfileRepository.findByEmailIgnoreCase(email).ifPresent(found -> {
            if (currentProfileId == null || !found.getId().equals(currentProfileId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A customer profile already exists with email: " + email
                );
            }
        });
    }

    private CustomerProfile saveProfile(CustomerProfile profile, String email) {
        try {
            return customerProfileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer profile already exists with email: " + email,
                    ex
            );
        }
    }

    private String normalizeRequiredText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
        }
        return value.trim();
    }

    private String normalizeEmail(String email) {
        String trimmed = normalizeRequiredText(email, "Email");
        int atIndex = trimmed.indexOf('@');
        if (atIndex <= 0 || atIndex != trimmed.lastIndexOf('@') || atIndex == trimmed.length() - 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email must be a valid email address");
        }
        return trimmed;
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

    private CustomerProfileResponse toResponse(CustomerProfile profile) {
        return new CustomerProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getDescription(),
                List.copyOf(profile.getTags())
        );
    }
}
