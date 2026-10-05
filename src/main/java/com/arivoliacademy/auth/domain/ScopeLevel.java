package com.arivoliacademy.auth.domain;

/**
 * Level of the hierarchy a session is working in, from broadest to narrowest.
 */
public enum ScopeLevel {
    PLATFORM,
    TENANT,
    ORGANIZATION,
    ORGANIZATION_UNIT
}
