package com.mccloudsave;

import com.mccloudsave.auth.GoogleDriveAuthTest;
import com.mccloudsave.cloud.CloudSaveManagerTest;
import com.mccloudsave.cloud.CloudSaveMetadataTest;
import com.mccloudsave.integration.LauncherDetectionIntegrationTest;
import com.mccloudsave.launcher.LauncherDetectorTest;
import com.mccloudsave.launcher.LauncherTypeTest;
import com.mccloudsave.ui.WorldInfoPanelTest;
import com.mccloudsave.util.CompressionUtilsTest;
import com.mccloudsave.world.MinecraftWorldTest;
import com.mccloudsave.world.WorldOperationsTest;
import com.mccloudsave.world.WorldScannerTest;
import org.junit.runner.RunWith;
import org.junit.runners.Suite;

/**
 * Test suite that runs all unit and integration tests
 */
@RunWith(Suite.class)
@Suite.SuiteClasses({
    // Model/Entity Tests
    LauncherTypeTest.class,
    MinecraftWorldTest.class,
    
    // Utility Tests
    CompressionUtilsTest.class,
    
    // Core Component Tests
    LauncherDetectorTest.class,
    WorldScannerTest.class,
    WorldOperationsTest.class,
    
    // Cloud/Authentication Tests
    GoogleDriveAuthTest.class,
    CloudSaveManagerTest.class,
    CloudSaveMetadataTest.class,
    
    // UI Tests  
    WorldInfoPanelTest.class,
    
    // Integration Tests
    LauncherDetectionIntegrationTest.class
})
public class AllTestsSuite {
    // This class remains empty. It is used only as a holder for the above annotations.
    
    /**
     * Main method to run all tests programmatically
     */
    public static void main(String[] args) {
        org.junit.runner.JUnitCore.main("com.mccloudsave.AllTestsSuite");
    }
}
