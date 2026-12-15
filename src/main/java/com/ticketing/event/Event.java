package com.ticketing.event;

import jakarta.persistence.*;

@Entity
public class Event {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    protected Event() {}

    public Event(String name) {
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
}
