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

import java.util.List;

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
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        CustomerProfile owner = resolveOwner(request.getOwnerId());

        RepairRequest repairRequest = new RepairRequest(
                normalizeRequiredText(request.getTitle(), "Title"),
                normalizeRequiredText(request.getDescription(), "Description"),
                CustomerProfileService.normalizeTags(request.getTags()),
                owner
        );

        RepairRequest saved = repairRequestRepository.save(repairRequest);
        return RepairRequestResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findAll() {
        return repairRequestRepository.findAll()
                .stream()
                .map(RepairRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse findById(Long id) {
        RepairRequest repairRequest = findEntityById(id);
        return RepairRequestResponse.from(repairRequest);
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        RepairRequest existing = findEntityById(id);
        CustomerProfile owner = resolveOwner(request.getOwnerId());

        existing.setTitle(normalizeRequiredText(request.getTitle(), "Title"));
        existing.setDescription(normalizeRequiredText(request.getDescription(), "Description"));
        existing.setTags(CustomerProfileService.normalizeTags(request.getTags()));
        existing.setOwner(owner);

        RepairRequest saved = repairRequestRepository.save(existing);
        repairRequestRepository.flush();
        return RepairRequestResponse.from(saved);
    }

    @Transactional
    public RepairRequestResponse patch(Long id, RepairRequestPatchRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is required");
        }

        RepairRequest existing = findEntityById(id);

        if (request.getOwnerId() != null) {
            existing.setOwner(resolveOwner(request.getOwnerId()));
        }
        if (request.getTitle() != null) {
            existing.setTitle(normalizeRequiredText(request.getTitle(), "Title"));
        }
        if (request.getDescription() != null) {
            existing.setDescription(normalizeRequiredText(request.getDescription(), "Description"));
        }
        if (request.getTags() != null) {
            existing.setTags(CustomerProfileService.normalizeTags(request.getTags()));
        }

        RepairRequest saved = repairRequestRepository.save(existing);
        repairRequestRepository.flush();
        return RepairRequestResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> searchByTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag search parameter must not be blank");
        }

        return repairRequestRepository.findDistinctByTag(tag.trim())
                .stream()
                .map(RepairRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findByOwnerId(Long ownerId) {
        resolveOwner(ownerId);
        return repairRequestRepository.findByOwner_Id(ownerId)
                .stream()
                .map(RepairRequestResponse::from)
                .toList();
    }

    private RepairRequest findEntityById(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Repair request ID is required");
        }
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repair request not found with id: " + id
                ));
    }

    private CustomerProfile resolveOwner(Long ownerId) {
        if (ownerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner ID is required");
        }
        return customerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Owner customer profile not found with id: " + ownerId
                ));
    }

    private static String normalizeRequiredText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + " must not be blank");
        }
        return value.trim();
    }
}
