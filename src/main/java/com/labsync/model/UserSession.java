package com.labsync.model;

/** Authenticated user identity, independent of JavaFX UI. */
public record UserSession(long id, String name, String role, String username) {}
