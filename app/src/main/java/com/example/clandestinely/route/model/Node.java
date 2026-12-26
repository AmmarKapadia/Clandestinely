package com.example.clandestinely.route.model;

/** One point on the campus map: a named place (FSKTM, LIB, ...) or a path junction (J001, ...). */
public final class Node {

    public static final String GROUP_JUNCTION = "junction";

    private final String id;
    private final String name;
    private final String group;
    private final double lat;
    private final double lon;

    public Node(String id, String name, String group, double lat, double lon) {
        this.id = id;
        this.name = name;
        this.group = group;
        this.lat = lat;
        this.lon = lon;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }

    /** Junctions are only used for routing; they are not shown as markers or in the pickers. */
    public boolean isJunction() { return GROUP_JUNCTION.equals(group); }
}
