package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public class CustomerProfilePatchRequest {

    @Pattern(regexp = "(?s).*\\S.*", message = "Name must not be blank when provided")
    @Size(max = 100, message = "Name must be at most 100 characters")
    private String name;

    @Pattern(regexp = "(?s).*\\S.*", message = "Email must not be blank when provided")
    @Email(message = "Email must be a valid email address")
    @Size(max = 255, message = "Email must be at most 255 characters")
    private String email;

    @Pattern(regexp = "(?s).*\\S.*", message = "Description must not be blank when provided")
    @Size(max = 2000, message = "Description must be at most 2000 characters")
    private String description;

    private List<
            @NotBlank(message = "Tag must not be blank")
            @Size(max = 50, message = "Tag must be at most 50 characters")
            String> tags;

    public CustomerProfilePatchRequest() {
    }

    public CustomerProfilePatchRequest(String name, String email, String description, List<String> tags) {
        this.name = name;
        this.email = email;
        this.description = description;
        this.tags = tags;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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
}
