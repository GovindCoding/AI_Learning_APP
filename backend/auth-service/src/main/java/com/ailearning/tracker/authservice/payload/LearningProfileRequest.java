package com.ailearning.tracker.authservice.payload;

import lombok.Getter;
import lombok.Setter;
import java.util.List;

@Getter
@Setter
public class LearningProfileRequest {
    private String currentLevel;
    private List<String> learningObjectives;
    private String programmingExperience;
    private List<String> programmingLanguages;
    private String developmentExperience;
    private String preferredLearningStyle;
    private String dailyAvailability;
    private String preferredSchedule;
    private List<Long> interestIds;
}
