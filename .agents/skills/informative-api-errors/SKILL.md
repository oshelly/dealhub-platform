---
name: informative-api-errors
description: Enforces specific, actionable, developer-friendly REST error responses (structured errors map, WARN logging of every 4xx) without leaking stack traces, SQL errors, or internal class names.
---

# Informative API Errors

Apply these rules whenever adding or changing `GlobalExceptionHandler`, a REST controller, request validation, or any exception that can reach an API client. They complement `exception-hierarchy/SKILL.md`, which owns the exception types and status mapping.

## 1. Specific `detail` Message
- Never return vague text such as `"Request contains invalid values."` for an input problem.
- Name the exact offending field, header, or parameter, the rejected value when it is safe, and the expected constraint. Examples:
  - `currency: unsupported value 'NIS' (expected: 'ILS')`
  - `Missing required header: 'Idempotency-Key'`
  - `amount: must be greater than 0`
- Domain exceptions (`ResourceNotFoundException`, `BusinessRuleException`, `ConflictException`) accept an optional `clientDetail` string, for example `new ResourceNotFoundException("Account 'acc-1' was not found.")`. It must follow these same rules; without it the generic `ErrorCode` safe message is returned.
- Echo a rejected value only when it is short (bounded length, single line) and not sensitive. Never echo credentials, tokens, account numbers, or personal data.

## 2. Structured `errors` Property
- Every `ProblemDetail` carries `tid`, `errorCode`, and an `errors` map of `field -> specific reason`.
- `errors` is always present; it is empty when no single input is at fault (for example 404, 409, 5xx).
- Keys are the client-facing names (JSON field, header name, parameter name). Several reasons for one key are joined with `; `.

## 3. Mandatory Server-Side Logging
- Every 4xx response (`400`, `404`, `409`, `422`) MUST be logged at `WARN` exactly once, in the handler, as `log.warn("API error [{}]: {}", errorCode, detail)`.
- The `tid` is attached by MDC, so the line is correlatable in the IntelliJ console and the JSON logs.
- Unexpected 5xx failures are logged at `ERROR` with the exception, server-side only.

## 4. Security Boundary
- Messages describe API inputs and business rules only.
- Never return or log into the response: stack traces, SQL or constraint names, exception messages from libraries, parser internals, or internal class and package names.
- Map framework exceptions (missing header or parameter, type mismatch, unreadable body) to friendly descriptions such as `a whole number` instead of Java type names.
- Unexpected failures keep the generic `ErrorCode` safe message.

## 5. Verification
- Add a `GlobalExceptionHandlerTest` case for every new error path: status, `errorCode`, `detail`, `errors`, `tid`, and the WARN log line.
- Add a test proving that sensitive exception text never appears in the response body.
