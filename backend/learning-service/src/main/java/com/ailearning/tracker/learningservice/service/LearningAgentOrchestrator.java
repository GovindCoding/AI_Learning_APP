package com.ailearning.tracker.learningservice.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class LearningAgentOrchestrator {

    public enum AgentRole {
        TEACHING_AGENT,
        RESEARCH_AGENT,
        CODING_AGENT,
        ASSESSMENT_AGENT,
        PLANNER_AGENT,
        RECOMMENDATION_AGENT,
        PROGRESS_AGENT,
        REVIEWER_AGENT
    }

    public record OrchestrationPlan(
            String workflowMode, // SINGLE_AGENT | MULTI_AGENT
            AgentRole primaryAgent,
            List<AgentRole> invokedAgents,
            String routingRationale
    ) {}

    /**
     * Routes simple single-concept queries to a single specialized agent and engages multi-agent
     * coordination only when retrieval, coding, planning, assessment, or quality review adds value.
     */
    public OrchestrationPlan route(
            String message,
            String actionType,
            String interactionMode,
            String teachingMode,
            boolean hasRetrievedRagChunks,
            boolean misconceptionDetected) {

        String norm = message != null ? message.toLowerCase() : "";
        String action = actionType != null ? actionType.toUpperCase() : "";

        AgentRole primary = AgentRole.TEACHING_AGENT;
        if ("PRACTICAL_IMPLEMENTATION".equals(action) || norm.contains("code") || norm.contains("java")
                || norm.contains("python") || norm.contains("bug") || norm.contains("implement")) {
            primary = AgentRole.CODING_AGENT;
        } else if ("TEST_KNOWLEDGE".equals(action) || "INTERVIEW".equalsIgnoreCase(teachingMode)
                || norm.contains("quiz") || norm.contains("interview")) {
            primary = AgentRole.ASSESSMENT_AGENT;
        } else if (norm.contains("roadmap") || norm.contains("plan") || norm.contains("schedule")) {
            primary = AgentRole.PLANNER_AGENT;
        } else if (norm.contains("progress") || norm.contains("score") || norm.contains("analytics")) {
            primary = AgentRole.PROGRESS_AGENT;
        }

        List<AgentRole> invoked = new ArrayList<>();
        invoked.add(primary);

        boolean needsResearch = hasRetrievedRagChunks || norm.contains("doc") || norm.contains("rag")
                || norm.contains("source") || norm.contains("architecture");
        if (needsResearch && primary != AgentRole.RESEARCH_AGENT) {
            invoked.add(AgentRole.RESEARCH_AGENT);
        }
        if (misconceptionDetected) {
            invoked.add(AgentRole.RECOMMENDATION_AGENT);
            invoked.add(AgentRole.REVIEWER_AGENT);
        } else if ("EXPERT".equalsIgnoreCase(teachingMode) || "DETAILED".equalsIgnoreCase(teachingMode)
                || "SOCRATIC".equalsIgnoreCase(interactionMode)) {
            invoked.add(AgentRole.REVIEWER_AGENT);
        }

        boolean multi = invoked.size() > 1;
        String rationale = multi
                ? "Multi-agent coordination (" + invoked + ") used for grounded retrieval, coding/assessment, or pedagogical quality verification."
                : "Single-agent fast path (" + primary + ") sufficient for concise query.";

        return new OrchestrationPlan(multi ? "MULTI_AGENT" : "SINGLE_AGENT", primary, invoked, rationale);
    }
}
