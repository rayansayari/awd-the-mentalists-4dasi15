package com.awd.provider.event;

import java.util.List;

/** Charge utile metier des evenements RabbitMQ du Provider Service. */
public record ProviderEventData(
        Long userId,
        String professionalName,
        String description,
        Integer experienceYears,
        List<Long> skills,
        List<String> skillNames,
        String serviceZone,
        List<String> serviceZones,
        String status
) {}
