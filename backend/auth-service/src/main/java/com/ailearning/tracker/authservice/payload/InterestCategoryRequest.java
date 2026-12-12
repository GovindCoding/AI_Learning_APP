package com.ailearning.tracker.authservice.payload;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InterestCategoryRequest {
    private String name;
    private String description;
    private String categoryType;
    private Boolean active;
}
