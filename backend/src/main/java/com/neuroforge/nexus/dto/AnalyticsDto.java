package com.neuroforge.nexus.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class AnalyticsDto {

    public record SprintAnalytics(
            UUID sprintId,
            String sprintName,
            String projectName,
            int committedPoints,
            int completedPoints,
            int remainingPoints,
            double velocity,
            int completionPercentage,
            int totalTasks,
            int completedTasks,
            int inProgressTasks,
            int blockedTasks
    ) {}

    public record BurndownPoint(
            LocalDate date,
            double idealRemaining,
            double actualRemaining
    ) {}

    public record BurndownChart(
            UUID sprintId,
            String sprintName,
            int totalPoints,
            List<BurndownPoint> points
    ) {}

    public record VelocityEntry(
            UUID sprintId,
            String sprintName,
            int committedPoints,
            int completedPoints,
            int remainingPoints,
            double velocity,
            int completionPercentage
    ) {}

    public record VelocityChart(
            UUID projectId,
            String projectName,
            double averageVelocity,
            List<VelocityEntry> sprints
    ) {}
}
