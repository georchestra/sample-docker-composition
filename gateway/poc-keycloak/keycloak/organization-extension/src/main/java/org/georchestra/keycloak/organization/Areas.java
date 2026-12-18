package org.georchestra.keycloak.organization;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.keycloak.util.JsonSerialization;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.geojson.GeoJsonReader;
import org.locationtech.jts.operation.union.UnaryUnionOp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Geometries areas of competence are made of (e.g. cities), by code: the console's AreasUrl / AreasKey */
class Areas {

    private final Map<String, Geometry> geometries = new HashMap<>();

    /** The feature collection, with a {@code georchestra} member naming its code, name and group properties */
    final String json;

    Areas(String url, String key, String name, String group) throws IOException, ParseException {
        ObjectNode collection = (ObjectNode) JsonSerialization.mapper.readTree(URI.create(url).toURL());
        collection.putObject("georchestra").put("key", key).put("name", name).put("group", group);
        json = collection.toString();
        GeoJsonReader reader = new GeoJsonReader();
        for (JsonNode feature : collection.path("features")) {
            JsonNode code = feature.path("properties").path(key);
            JsonNode geometry = feature.path("geometry");
            if (code.isValueNode() && geometry.isObject()) {
                geometries.put(code.asText(), reader.read(geometry.toString()));
            }
        }
    }

    /** Union of the geometries of these codes, empty if none is known */
    Geometry union(List<String> codes) {
        List<Geometry> parts = codes.stream().map(geometries::get).filter(Objects::nonNull).map(g -> g.buffer(0))
                .toList();
        return parts.isEmpty() ? new GeometryFactory().createEmpty(2) : UnaryUnionOp.union(parts);
    }
}
