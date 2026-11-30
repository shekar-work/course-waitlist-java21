package com.example.waitlist;

import java.util.List;

/** Immutable, consistent view of an offering's state. Lists are in FIFO/enrollment order. */
public record Snapshot(String courseId, int capacity, List<String> enrolled, List<String> waitlist) {

    public Snapshot {
        enrolled = List.copyOf(enrolled);
        waitlist = List.copyOf(waitlist);
    }

    public int openSeats() {
        return capacity - enrolled.size();
    }
}
