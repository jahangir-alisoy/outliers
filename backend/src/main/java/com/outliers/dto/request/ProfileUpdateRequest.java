package com.outliers.dto.request;

import jakarta.validation.constraints.Size;

public record ProfileUpdateRequest(@Size(max = 60) String firstName,
                                   @Size(max = 60) String lastName,
                                   @Size(max = 120) String headline,
                                   @Size(max = 2000) String bio,
                                   @Size(max = 80) String location,
                                   @Size(max = 200) String linkedin,
                                   @Size(max = 200) String github,
                                   @Size(max = 200) String instagram,
                                   @Size(max = 200) String website,
                                   String language,
                                   Boolean emailReminders) {
}
