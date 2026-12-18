package com.promptforge.studio.prompt.entity;

public enum OptimizationObjective {
    CLARITY("Clarity & Conciseness", "Eliminate ambiguity, organize instructions cleanly, and keep guidance concise."),
    CORRECTNESS("Correctness & Technical Accuracy", "Add verification checks, concrete constraints, and guardrails against inaccurate or hallucinated details."),
    COMPLETENESS("Completeness & Edge Cases", "Ensure requirements, failure paths, null/boundary cases, and validation steps are explicitly addressed."),
    INSTRUCTION_ADHERENCE("Instruction & Format Adherence", "Enforce strict role framing, explicit output formatting rules, and negative constraints."),
    TOKEN_EFFICIENCY("Token Efficiency & Cost Reduction", "Preserve all technical intent and template variables while removing redundant phrasing to cut token usage.");

    private final String label;
    private final String guidance;

    OptimizationObjective(String label, String guidance) {
        this.label = label;
        this.guidance = guidance;
    }

    public String getLabel() {
        return label;
    }

    public String getGuidance() {
        return guidance;
    }
}
