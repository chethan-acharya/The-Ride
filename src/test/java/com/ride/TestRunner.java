package com.ride;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Offline zero-network runner that executes all @Test methods in CampusRideTest
 * using the JUnit 5 Jupiter API Assertions already present on the classpath.
 */
public class TestRunner {

    public static void main(String[] args) {
        Class<?> testClass = CampusRideTest.class;
        int passed = 0;
        int failed = 0;

        System.out.println("Running JUnit 5 tests in " + testClass.getName() + "...");
        for (Method m : testClass.getDeclaredMethods()) {
            if (!m.isAnnotationPresent(Test.class)) {
                continue;
            }
            try {
                Object instance = testClass.getDeclaredConstructor().newInstance();
                m.invoke(instance);
                passed++;
                System.out.println("  [PASS] " + m.getName());
            } catch (InvocationTargetException e) {
                failed++;
                Throwable cause = e.getCause() != null ? e.getCause() : e;
                System.err.println("  [FAIL] " + m.getName() + " -> " + cause.getMessage());
                cause.printStackTrace(System.err);
            } catch (Exception e) {
                failed++;
                System.err.println("  [ERROR] " + m.getName() + " -> " + e.getMessage());
            }
        }
        System.out.printf("Summary: %d passed, %d failed%n", passed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }
}
