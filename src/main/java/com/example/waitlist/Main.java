package com.example.waitlist;

import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

/**
 * Tiny REPL demo (CS101, capacity 2, prerequisite CS100).
 * Commands: register id [done,courses] | enroll id | drop id | complete id course | revoke id course | status | quit
 */
public final class Main {

    public static void main(String[] args) {
        InMemoryLearnerDirectory dir = new InMemoryLearnerDirectory();
        CourseOffering offering = new CourseOffering("CS101", 2, Set.of("CS100"), dir);
        System.out.println("CS101: capacity=2, prereqs=[CS100]");
        Scanner in = new Scanner(System.in);
        while (in.hasNextLine()) {
            String[] p = in.nextLine().trim().split("\\s+");
            if (p.length == 0 || p[0].isEmpty()) {
                continue;
            }
            try {
                switch (p[0].toLowerCase()) {
                    case "register" -> {
                        List<String> done = p.length > 2 ? Arrays.asList(p[2].split(",")) : List.of();
                        dir.register(p[1], done);
                        System.out.println("registered " + p[1]);
                    }
                    case "enroll" -> print(offering.enroll(p[1]));
                    case "drop" -> print(offering.drop(p[1]));
                    case "complete" -> {
                        dir.recordCompletion(p[1], p[2]);
                        System.out.println("promoted: " + offering.reevaluateWaitlist());
                    }
                    case "revoke" -> {
                        dir.revokeCompletion(p[1], p[2]);
                        System.out.println("revoked");
                    }
                    case "status" -> System.out.println(offering.snapshot());
                    case "quit", "exit" -> {
                        return;
                    }
                    default -> System.out.println("usage: register|enroll|drop|complete|revoke|status|quit");
                }
            } catch (RuntimeException e) {
                System.out.println("ERROR - " + e.getMessage());
            }
        }
    }

    private static void print(Result r) {
        System.out.println(r.status() + " - " + r.message());
    }
}
