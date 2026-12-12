package com.ailearning.tracker.authservice.payload;

import lombok.Getter;
import lombok.Setter;
import java.util.Set;

@Getter
@Setter
public class AdminUserRequest {
    private String username;
    private String email;
    private String password;
    private Set<String> roles;
    private Boolean enabled;
    private Boolean onboardingDone;
    private Integer level;
    private Integer xp;
}
