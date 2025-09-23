package com.mccloudsave.launcher;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for LauncherType enum
 */
public class LauncherTypeTest {
    
    @Test
    public void testEnumValues() {
        LauncherType[] types = LauncherType.values();
        
        assertEquals("Should have 5 launcher types", 5, types.length);
        
        // Verify all expected types exist
        boolean hasVanilla = false, hasCurseForge = false, hasPrism = false, hasTechnic = false, hasUnknown = false;
        
        for (LauncherType type : types) {
            switch (type) {
                case VANILLA:
                    hasVanilla = true;
                    break;
                case CURSEFORGE:
                    hasCurseForge = true;
                    break;
                case PRISM:
                    hasPrism = true;
                    break;
                case TECHNIC:
                    hasTechnic = true;
                    break;
                case UNKNOWN:
                    hasUnknown = true;
                    break;
            }
        }
        
        assertTrue("Should have VANILLA type", hasVanilla);
        assertTrue("Should have CURSEFORGE type", hasCurseForge);
        assertTrue("Should have PRISM type", hasPrism);
        assertTrue("Should have TECHNIC type", hasTechnic);
        assertTrue("Should have UNKNOWN type", hasUnknown);
    }
    
    @Test
    public void testVanillaLauncherType() {
        LauncherType vanilla = LauncherType.VANILLA;
        
        assertEquals("Display name should match", "Minecraft Launcher", vanilla.getDisplayName());
        assertEquals("Description should match", "Official Minecraft Launcher", vanilla.getDescription());
        assertEquals("toString should return display name", "Minecraft Launcher", vanilla.toString());
    }
    
    @Test
    public void testCurseForgeType() {
        LauncherType curseforge = LauncherType.CURSEFORGE;
        
        assertEquals("Display name should match", "CurseForge", curseforge.getDisplayName());
        assertEquals("Description should match", "CurseForge Launcher", curseforge.getDescription());
        assertEquals("toString should return display name", "CurseForge", curseforge.toString());
    }
    
    @Test
    public void testPrismType() {
        LauncherType prism = LauncherType.PRISM;
        
        assertEquals("Display name should match", "Prism Launcher", prism.getDisplayName());
        assertEquals("Description should match", "Prism Launcher", prism.getDescription());
        assertEquals("toString should return display name", "Prism Launcher", prism.toString());
    }
    
    @Test
    public void testTechnicType() {
        LauncherType technic = LauncherType.TECHNIC;
        
        assertEquals("Display name should match", "Technic Launcher", technic.getDisplayName());
        assertEquals("Description should match", "Technic Platform Launcher", technic.getDescription());
        assertEquals("toString should return display name", "Technic Launcher", technic.toString());
    }
    
    @Test
    public void testUnknownType() {
        LauncherType unknown = LauncherType.UNKNOWN;
        
        assertEquals("Display name should match", "Unknown", unknown.getDisplayName());
        assertEquals("Description should match", "Unknown or unsupported launcher", unknown.getDescription());
        assertEquals("toString should return display name", "Unknown", unknown.toString());
    }
    
    @Test
    public void testValueOf() {
        assertEquals("valueOf should work for VANILLA", LauncherType.VANILLA, LauncherType.valueOf("VANILLA"));
        assertEquals("valueOf should work for CURSEFORGE", LauncherType.CURSEFORGE, LauncherType.valueOf("CURSEFORGE"));
        assertEquals("valueOf should work for PRISM", LauncherType.PRISM, LauncherType.valueOf("PRISM"));
        assertEquals("valueOf should work for TECHNIC", LauncherType.TECHNIC, LauncherType.valueOf("TECHNIC"));
        assertEquals("valueOf should work for UNKNOWN", LauncherType.UNKNOWN, LauncherType.valueOf("UNKNOWN"));
    }
    
    @Test(expected = IllegalArgumentException.class)
    public void testValueOf_InvalidValue() {
        LauncherType.valueOf("INVALID_LAUNCHER");
    }
    
    @Test
    public void testEnumComparison() {
        LauncherType type1 = LauncherType.VANILLA;
        LauncherType type2 = LauncherType.VANILLA;
        LauncherType type3 = LauncherType.CURSEFORGE;
        
        assertEquals("Same enum values should be equal", type1, type2);
        assertNotEquals("Different enum values should not be equal", type1, type3);
        
        assertTrue("Same enum values should have same hash code", type1.hashCode() == type2.hashCode());
    }
    
    @Test
    public void testEnumInSwitchStatement() {
        // Test that enum can be used in switch statements
        LauncherType type = LauncherType.CURSEFORGE;
        String result;
        
        switch (type) {
            case VANILLA:
                result = "Official";
                break;
            case CURSEFORGE:
                result = "Modded";
                break;
            case PRISM:
                result = "Alternative";
                break;
            case TECHNIC:
                result = "Legacy";
                break;
            case UNKNOWN:
                result = "Unknown";
                break;
            default:
                result = "Error";
                break;
        }
        
        assertEquals("Switch statement should work correctly", "Modded", result);
    }
    
    @Test
    public void testEnumSerialization() {
        // Test that enum can be converted to string and back
        for (LauncherType type : LauncherType.values()) {
            String name = type.name();
            LauncherType reconstructed = LauncherType.valueOf(name);
            assertEquals("Enum should serialize/deserialize correctly", type, reconstructed);
        }
    }
}
