package com.example.clandestinely.route.data;

import android.content.Context;

import com.example.clandestinely.data.local.AssetText;
import com.example.clandestinely.route.model.CampusGraph;
import com.example.clandestinely.route.model.Edge;
import com.example.clandestinely.route.model.LatLon;
import com.example.clandestinely.route.model.Node;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The only place that reads the campus map data.
 * It loads data/campus_graph.json, which app/build.gradle.kts packs into the app as an asset.
 */
public class GraphRepository {

    public static final String ASSET_NAME = "campus_graph.json";

    /** Read once and shared by the Route screen, Report and Ask CuacaUM. */
    private static CampusGraph cached;

    private final Context appContext;

    public GraphRepository(Context context) {
        this.appContext = context.getApplicationContext();
    }

    /** Reads and parses the file. Takes a moment, so call it off the main (screen) thread. */
    public CampusGraph load() throws IOException, JSONException {
        synchronized (GraphRepository.class) {
            if (cached == null) cached = parse(AssetText.read(appContext, ASSET_NAME));
            return cached;
        }
    }

    /** Turns the JSON text into a CampusGraph. Public so it can be unit-tested. */
    public static CampusGraph parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);

        List<Node> nodes = new ArrayList<>();
        JSONArray nodeArray = root.getJSONArray("nodes");
        for (int i = 0; i < nodeArray.length(); i++) {
            JSONObject o = nodeArray.getJSONObject(i);
            String id = o.getString("id");
            nodes.add(new Node(
                    id,
                    o.optString("name", id),
                    o.optString("group", ""),
                    o.getDouble("lat"),
                    o.getDouble("lon")));
        }

        List<Edge> edges = new ArrayList<>();
        JSONArray edgeArray = root.optJSONArray("edges");
        if (edgeArray != null) {
            for (int i = 0; i < edgeArray.length(); i++) {
                JSONObject o = edgeArray.getJSONObject(i);
                edges.add(new Edge(
                        o.getString("id"),
                        o.getString("from"),
                        o.getString("to"),
                        o.getDouble("distance_m"),
                        boolOrNull(o, "covered"),
                        doubleOrNull(o, "shade_score"),
                        boolOrNull(o, "flood_prone"),
                        boolOrNull(o, "traffic_peak"),
                        boolOrNull(o, "step_free"),
                        readGeometry(o.optJSONArray("geometry"))));
            }
        }
        return new CampusGraph(nodes, edges);
    }

    // ---------- small helpers ----------

    /** JSON null or a missing key both become Java null ("unknown"). */
    private static Boolean boolOrNull(JSONObject o, String key) throws JSONException {
        return o.isNull(key) ? null : o.getBoolean(key);
    }

    private static Double doubleOrNull(JSONObject o, String key) throws JSONException {
        return o.isNull(key) ? null : o.getDouble(key);
    }

    private static List<LatLon> readGeometry(JSONArray points) throws JSONException {
        List<LatLon> result = new ArrayList<>();
        if (points == null) {
            return result;
        }
        for (int i = 0; i < points.length(); i++) {
            JSONArray p = points.getJSONArray(i);
            result.add(new LatLon(p.getDouble(0), p.getDouble(1)));
        }
        return result;
    }
}
