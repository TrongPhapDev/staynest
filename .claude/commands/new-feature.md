Guide me through a new feature module in the order below. In default learning mode, these are steps for me to implement; give purpose, hints and verification rather than writing production files. Implement/edit only when I explicitly request it, per `docs/PROJECT-RULES.md`.

## Step 1: Understand Context
- Read `docs/README.md` and `docs/PROJECT-RULES.md` unless already in context.
- Use the routing table and search headings; read only this feature's sections in `docs/system/ARCHITECTURE.md`, `docs/system/BUSINESS_RULES.md`, `docs/system/DATABASE.md`, `docs/system/API_SPEC.md`, `docs/system/CODING_CONVENTIONS.md` and `docs/system/TEST_SCENARIOS.md` as relevant.
- Read affected module source and its CONTEXT.md if present; do not assume every module has one.
- Clarify only missing requirements that block a correct implementation; continue independent work meanwhile.

## Step 2: Create Package Structure
```
feature/{feature_name}/
├── {Feature}.java                    # Entity
├── {Feature}Controller.java          # REST controller
├── {Feature}Service.java             # Service interface
├── {Feature}ServiceImpl.java         # Service implementation
├── {Feature}Repository.java          # JPA repository
└── dto/
    ├── Create{Feature}Request.java   # Create request DTO (record)
    ├── Update{Feature}Request.java   # Update request DTO (record)
    └── {Feature}Response.java        # Response DTO (record + fromEntity)
```

Test files (mirror same package under `src/test/java`):
```
feature/{feature_name}/
├── {Feature}ServiceImplTest.java     # Unit test — service logic
└── {Feature}ControllerTest.java      # Integration test — full HTTP flow
```

## Step 3: Implement in This Order
1. **Entity** — fields, JPA annotations, relationships, audit fields (createdAt/updatedAt)
2. **Repository** — extend JpaRepository, add custom query methods if needed
3. **DTOs** — request records with validation, response record with `fromEntity()`
4. **Service interface** — define contract (method signatures only)
5. **Service implementation** — business logic, entity ↔ DTO conversion, @Transactional
6. **Controller** — endpoints, @Valid, wrap response in ApiResponse

## Step 4: Write Tests

### Unit Tests — `{Feature}ServiceImplTest.java`
```
@ExtendWith(MockitoExtension.class)
```
Mock all dependencies (repository, other services). Test service logic only.

Required test cases per service method:
- **Create**: success, validation fail (duplicate/conflict), related entity not found
- **GetById**: success (found), not found → ResourceNotFoundException
- **GetAll**: returns list, returns empty list
- **Update**: success, not found, validation fail
- **Delete**: success, not found

Naming: `methodName_scenario_expectedResult`
Every test has `@DisplayName` describing behavior.

### Integration Tests — `{Feature}ControllerTest.java`
```
@SpringBootTest
@AutoConfigureMockMvc
```
Test full HTTP flow: request → controller → service → repository → response.

Required test cases per endpoint:
- **POST**: 201 success, 400 validation error, 409 duplicate, 401 unauthorized
- **GET /{id}**: 200 success, 404 not found, 401 unauthorized
- **GET (list)**: 200 with pagination
- **PATCH / command endpoint**: use this endpoint's documented method/status; test validation, state and ownership
- **DELETE**: 200 success, 404 not found

Verify: status code, response body structure (statusCode, data, message), content type.

### What NOT to Test
- Getters/setters on entities
- JPA repository built-in methods (findById, save — Spring already tests these)
- Simple DTOs with no logic

## Step 5: Follow These Rules
- Constructor injection only (private final + explicit constructor)
- Controller injects Service interface, not ServiceImpl
- JSON responses wrapped in `ApiResponse<T>`; gateway ACK and file download follow their protocol exceptions
- `@Valid` on every `@RequestBody`
- `FetchType.LAZY` on all relationships
- Custom exceptions (ResourceNotFoundException, InvalidRequestException)
- No entity returned from controller — always DTO

## Step 6: Update Documentation
- Update relevant sections in `docs/system/API_SPEC.md` with new endpoints
- Update `docs/system/DATABASE.md` if new table/columns added, plus affected business rules and acceptance cases
- Create `CONTEXT.md` inside the feature package (use /write-context command)
- Update `docs/PROJECT-STATUS.md` and the relevant module in `docs/system/IMPLEMENTATION_CHECKLIST.md` only after implementation and checks are verified (use /update-status)

## Step 7: Verify
- Code compiles with no errors
- All tests pass (old + new)
- No file exceeds 300 lines
- No method exceeds 50 lines
- Check completion criteria in `docs/system/CODING_CONVENTIONS.md` section 16
