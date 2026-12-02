# TMS API Versioning Policy

## 1. Versioning Strategy

The Training Management System uses URL-based major API versioning, such as `/api/v1/courses` and `/api/v2/courses`.

Existing API contracts remain stable throughout their supported lifecycle.

## 2. Breaking Changes

A new major version is required for incompatible changes, including:

- Removing or renaming existing response fields.
- Changing field data types or structures.
- Introducing mandatory request fields.
- Changing established HTTP status codes.
- Tightening existing validation requirements.
- Changing documented default sorting or observable behavior.

## 3. Non-Breaking Changes

Backward-compatible changes do not require a new version. Examples include adding optional fields, introducing new endpoints, adding optional query parameters, and improving internal implementations without changing observable contracts.

## 4. Deprecation and Sunset

Deprecated API versions remain operational for a minimum of six months after their successor is released.

API v1 lifecycle:

- Deprecation: July 1, 2026.
- Earliest policy-compliant sunset, assuming v2 was released July 1: January 1, 2027.
- Successor: API v2.

Retirement requires an explicit deployment change and migration readiness review.

## 5. Communication

Deprecation must be communicated through HTTP Deprecation, Sunset, and Link headers, release notes, notifications to API consumer teams, and a scheduled retirement announcement.

## 6. Migration

Clients may migrate directly to any supported successor version without adopting intermediate versions.

## 7. Engineering Principles

Business logic should remain independent of API versions wherever possible. Version-specific contracts belong at the API boundary. Contract tests must protect supported versions from incompatible changes.
