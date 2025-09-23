# Minecraft Cloud Save - Test Suite

This directory contains comprehensive unit, integration, and UI tests for the Minecraft Cloud Save application.

## Test Structure

### Test Categories

#### 1. **Unit Tests**
- **Model Tests**: `launcher/LauncherTypeTest.java`, `world/MinecraftWorldTest.java`, `cloud/CloudSaveMetadataTest.java`
- **Utility Tests**: `util/CompressionUtilsTest.java`
- **Component Tests**: `launcher/LauncherDetectorTest.java`, `world/WorldScannerTest.java`, `world/WorldOperationsTest.java`
- **Authentication Tests**: `auth/GoogleDriveAuthTest.java`
- **Cloud Tests**: `cloud/CloudSaveManagerTest.java`

#### 2. **Integration Tests**
- **Launcher Integration**: `integration/LauncherDetectionIntegrationTest.java`

#### 3. **UI Tests**
- **Panel Tests**: `ui/WorldInfoPanelTest.java`

#### 4. **Test Utilities**
- **Test Utils**: `TestUtils.java` - Shared utilities for creating test data and in-memory file systems
- **Test Suite**: `AllTestsSuite.java` - Runs all tests together

## Test Technologies

### Dependencies
- **JUnit 4.13.2**: Main testing framework
- **Mockito 3.12.4**: Mocking framework for unit tests
- **PowerMock 2.0.9**: For static method mocking
- **Google Jimfs 1.2**: In-memory file system for testing
- **AssertJ Swing 3.17.1**: GUI testing framework

### Coverage Tools
- **JaCoCo**: Code coverage reporting
- **Maven Surefire**: Test execution and reporting

## Running Tests

### All Tests
```bash
mvn test
```

### Specific Test Categories
```bash
# Unit tests only
mvn test -Dtest="**/*Test"

# Integration tests only
mvn test -Dtest="**/integration/*"

# UI tests only
mvn test -Dtest="**/ui/*"
```

### Test Suite
```bash
mvn test -Dtest="AllTestsSuite"
```

### With Coverage Report
```bash
mvn clean test jacoco:report
# Report available at: target/site/jacoco/index.html
```

## Test Design Patterns

### 1. **In-Memory File Systems**
Tests use Google Jimfs to create isolated, in-memory file systems:
```java
FileSystem fileSystem = TestUtils.createInMemoryFileSystem();
Path testWorld = TestUtils.createTestWorld(fileSystem, "TestWorld");
```

### 2. **Mock Objects**
External dependencies are mocked using Mockito:
```java
@Mock
private GoogleDriveAuth mockGoogleAuth;

@Mock
private Drive mockDriveService;
```

### 3. **Test Data Builders**
Helper methods create consistent test data:
```java
MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "TestWorld");
ModpackInstallation modpack = TestUtils.createTestModpackInstallation(fileSystem, LauncherType.VANILLA, "TestModpack");
```

### 4. **UI Testing**
UI components are tested using AssertJ Swing:
```java
@Before
public void setUp() {
    JFrame testFrame = GuiActionRunner.execute(() -> {
        worldInfoPanel = new WorldInfoPanel();
        // ... setup
    });
    frameFixture = new FrameFixture(testFrame);
    frameFixture.show();
}
```

## Test Coverage

### Covered Components

#### ✅ **Launcher System**
- `LauncherType` enum - 100% coverage
- `LauncherDetector` - Core functionality with mocked file operations
- `ModpackInstallation` and `LauncherInstallation` models

#### ✅ **World Management**
- `MinecraftWorld` model - Complete coverage including equals/hashCode
- `WorldScanner` - World discovery and metadata extraction
- `WorldOperations` - File operations (duplicate, delete, unique naming)

#### ✅ **Cloud Integration**
- `GoogleDriveAuth` - Authentication flow and error handling
- `CloudSaveManager` - Upload/download operations with progress tracking
- `CloudSaveMetadata` - Metadata model and formatting

#### ✅ **Utilities**
- `CompressionUtils` - ZIP compression/decompression with progress callbacks
- `TestUtils` - Test data creation and file system utilities

#### ✅ **UI Components**
- `WorldInfoPanel` - Information display and state management

#### ✅ **Integration Flows**
- End-to-end launcher detection and world scanning
- Multi-launcher support testing
- Error handling across components

### Test Metrics

| Component | Test Classes | Test Methods | Coverage Focus |
|-----------|-------------|--------------|----------------|
| Models | 3 | 45+ | Data integrity, validation, formatting |
| Utilities | 2 | 25+ | File operations, compression, error handling |
| Core Logic | 4 | 60+ | Business logic, integration points |
| Cloud/Auth | 2 | 30+ | External API integration, authentication |
| UI | 1 | 15+ | User interaction, state management |
| Integration | 1 | 10+ | End-to-end workflows |

## Mock Strategy

### File System Operations
- Use Google Jimfs for in-memory file systems
- Create realistic directory structures for each launcher type
- Test both success and failure scenarios

### External Services
- Mock Google Drive API calls with realistic responses
- Test authentication success/failure paths
- Simulate network errors and API limits

### UI Components
- Use AssertJ Swing for component testing
- Test user interactions and state changes
- Verify visual updates and event handling

## Common Test Patterns

### 1. **Setup and Teardown**
```java
@Before
public void setUp() {
    fileSystem = TestUtils.createInMemoryFileSystem();
    // ... setup test data
}

@After
public void tearDown() throws Exception {
    if (fileSystem != null) {
        fileSystem.close();
    }
}
```

### 2. **Progress Callback Testing**
```java
AtomicInteger progressCallCount = new AtomicInteger(0);
double[] lastProgress = {0.0};

someOperation(progress -> {
    progressCallCount.incrementAndGet();
    lastProgress[0] = progress;
    assertTrue("Progress should be between 0 and 1", progress >= 0.0 && progress <= 1.0);
});

assertTrue("Progress callback should be called", progressCallCount.get() > 0);
assertEquals("Final progress should be 1.0", 1.0, lastProgress[0], 0.01);
```

### 3. **Exception Testing**
```java
@Test(expected = IllegalArgumentException.class)
public void testInvalidInput() {
    someMethod("invalid-input");
}

// Or with try-catch for more specific assertions
@Test
public void testErrorHandling() {
    try {
        someOperation();
        fail("Should throw exception");
    } catch (SpecificException e) {
        assertTrue("Should contain expected message", e.getMessage().contains("expected"));
    }
}
```

## Continuous Integration

### Test Execution
- Tests run in headless mode for CI environments
- JaCoCo generates coverage reports
- Surefire provides detailed test reports

### Quality Gates
- Minimum 80% code coverage target
- All tests must pass for builds
- Integration tests verify cross-component functionality

## Adding New Tests

### For New Components
1. Create test class in appropriate package under `src/test/java`
2. Add to `AllTestsSuite.java`
3. Use existing test patterns and utilities
4. Include both positive and negative test cases

### For New Features
1. Add unit tests for individual methods
2. Add integration tests for feature workflows
3. Update existing tests if interfaces change
4. Ensure adequate coverage of edge cases

## Known Limitations

### File System Mocking
- Some launcher detection tests have limited coverage due to the complexity of mocking file system operations across different OS platforms
- Real file system integration would require platform-specific test environments

### Google Drive API
- Limited to mocking API responses rather than full integration testing
- Real API tests would require test credentials and cleanup procedures

### UI Testing
- Basic component testing implemented
- Full application UI testing would require more comprehensive scenarios

## Future Improvements

1. **Enhanced Integration Tests**: Real file system testing in Docker containers
2. **API Integration Tests**: Test environment with Google Drive test accounts
3. **Performance Tests**: Load testing for large world files and multiple operations
4. **Cross-Platform Tests**: Automated testing on Windows, macOS, and Linux
5. **UI Automation**: Complete application workflow testing

## Troubleshooting

### Common Issues

#### Tests Fail in Headless Mode
- Ensure UI tests use `java.awt.headless=true` system property
- Check AssertJ Swing configuration for headless environments

#### File System Tests Fail
- Verify proper cleanup in `@After` methods
- Check for file handle leaks in test utilities

#### Mock Setup Issues
- Ensure all required mocks are properly configured
- Verify mock interactions match actual usage patterns

### Debugging Tests
```bash
# Run with verbose output
mvn test -X

# Run specific test with debug
mvn test -Dtest="SpecificTest" -Dmaven.surefire.debug

# Generate detailed reports
mvn test -Dsurefire.printSummary=true
```
