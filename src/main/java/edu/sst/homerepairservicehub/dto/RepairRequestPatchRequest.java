package edu.sst.homerepairservicehub.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public class RepairRequestPatchRequest {

    @Pattern(regexp = "(?s).*\\S.*", message = "Title must not be blank when provided")
    @Size(max = 200, message = "Title must be at most 200 characters")
    private String title;

    @Pattern(regexp = "(?s).*\\S.*", message = "Description must not be blank when provided")
    @Size(max = 2000, message = "Description must be at most 2000 characters")
    private String description;

    private List<
            @NotBlank(message = "Tag must not be blank")
            @Size(max = 50, message = "Tag must be at most 50 characters")
            String> tags;

    @JsonAlias("customerId")
    private Long ownerId;

    public RepairRequestPatchRequest() {
    }

    public RepairRequestPatchRequest(String title, String description, List<String> tags, Long ownerId) {
        this.title = title;
        this.description = description;
        this.tags = tags;
        this.ownerId = ownerId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}
