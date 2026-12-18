package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        String normalizedEmail = normalizeRequiredText(request.getEmail(), "Email");
        ensureEmailAvailable(normalizedEmail, null);

        CustomerProfile profile = new CustomerProfile(
                normalizeRequiredText(request.getName(), "Name"),
                normalizedEmail,
                normalizeRequiredText(request.getDescription(), "Description"),
                normalizeTags(request.getTags())
        );

        CustomerProfile saved = customerProfileRepository.save(profile);
        return CustomerProfileResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> findAll() {
        return customerProfileRepository.findAll()
                .stream()
                .map(CustomerProfileResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse findById(Long id) {
        CustomerProfile profile = findEntityById(id);
        return CustomerProfileResponse.from(profile);
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        CustomerProfile existing = findEntityById(id);
        String normalizedEmail = normalizeRequiredText(request.getEmail(), "Email");
        ensureEmailAvailable(normalizedEmail, id);

        existing.setName(normalizeRequiredText(request.getName(), "Name"));
        existing.setEmail(normalizedEmail);
        existing.setDescription(normalizeRequiredText(request.getDescription(), "Description"));
        existing.setTags(normalizeTags(request.getTags()));

        CustomerProfile saved = customerProfileRepository.save(existing);
        customerProfileRepository.flush();
        return CustomerProfileResponse.from(saved);
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        CustomerProfile existing = findEntityById(id);

        if (request.getEmail() != null) {
            String normalizedEmail = normalizeRequiredText(request.getEmail(), "Email");
            ensureEmailAvailable(normalizedEmail, id);
            existing.setEmail(normalizedEmail);
        }
        if (request.getName() != null) {
            existing.setName(normalizeRequiredText(request.getName(), "Name"));
        }
        if (request.getDescription() != null) {
            existing.setDescription(normalizeRequiredText(request.getDescription(), "Description"));
        }
        if (request.getTags() != null) {
            existing.setTags(normalizeTags(request.getTags()));
        }

        CustomerProfile saved = customerProfileRepository.save(existing);
        customerProfileRepository.flush();
        return CustomerProfileResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag search parameter must not be blank");
        }

        return customerProfileRepository.findDistinctByTag(tag.trim())
                .stream()
                .map(CustomerProfileResponse::from)
                .toList();
    }

    private CustomerProfile findEntityById(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Profile ID is required");
        }
        return customerProfileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer profile not found with id: " + id
                ));
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        Optional<CustomerProfile> existingWithEmail = customerProfileRepository.findByEmailIgnoreCase(email);
        if (existingWithEmail.isPresent()
                && (currentProfileId == null || !existingWithEmail.get().getId().equals(currentProfileId))) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer profile with contact email '" + email + "' already exists"
            );
        }
    }

    private static String normalizeRequiredText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
        }
        return value.trim();
    }

    static List<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> normalized = new ArrayList<>();
        Set<String> seenLower = new HashSet<>();
        for (String rawTag : rawTags) {
            if (rawTag == null || rawTag.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag must not be null or blank");
            }
            String trimmed = rawTag.trim();
            if (seenLower.add(trimmed.toLowerCase(Locale.ROOT))) {
                normalized.add(trimmed);
            }
        }
        return normalized;
    }
}
