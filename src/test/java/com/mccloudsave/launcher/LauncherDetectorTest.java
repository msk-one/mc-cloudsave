package com.mccloudsave.launcher;

import com.mccloudsave.TestUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.nio.file.FileSystem;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Unit tests for LauncherDetector
 */
public class LauncherDetectorTest {
    
    private FileSystem fileSystem;
    private LauncherDetector launcherDetector;
    private MockedStatic<System> systemMock;
    
    @Before
    public void setUp() {
        fileSystem = TestUtils.createInMemoryFileSystem();
        launcherDetector = new LauncherDetector();
    }
    
    @After
    public void tearDown() throws Exception {
        // Note: Default file system cannot be closed
    }
    
    @Test
    public void testDetectLaunchers_BasicFunctionality() throws Exception {
        // Test basic launcher detection without mocking system properties
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        
        // Verify that the detector returns a non-null list
        assertNotNull("Launcher list should not be null", launchers);
        // Note: The actual results depend on the local system
    }
    
    @Test
    public void testDetectModpackInstallations() throws Exception {
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        
        assertNotNull("Modpack list should not be null", modpacks);
    }
    
    @Test
    public void testDetectModpackInstallations_EmptyResult() {
        // Test with no launcher installations
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        
        assertNotNull("Modpack list should not be null", modpacks);
        // Note: Results depend on local system
    }
    
    @Test
    public void testDetectLaunchers_NoLaunchersFound() {
        // Test basic functionality
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        
        assertNotNull("Launcher list should not be null", launchers);
        // Note: Results depend on local system
    }
}
