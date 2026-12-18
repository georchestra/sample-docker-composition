package org.georchestra.keycloak.organization;

import java.util.List;

import org.keycloak.models.KeycloakSession;
import org.keycloak.services.managers.AppAuthManager;
import org.keycloak.services.managers.AuthenticationManager.AuthResult;
import org.keycloak.services.resource.RealmResourceProvider;
import org.locationtech.jts.io.geojson.GeoJsonWriter;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * {@code GET /realms/<realm>/georchestra/area-of-competence}, what the console served on
 * {@code /console/account/areaofcompetence}: the area of competence of the organization of the
 * user of the bearer token, as a GeoJSON geometry, {@code null} if it has none.
 */
public class AreaOfCompetenceResource implements RealmResourceProvider {

    private final KeycloakSession session;
    private final AreaOfCompetenceResourceFactory factory;

    AreaOfCompetenceResource(KeycloakSession session, AreaOfCompetenceResourceFactory factory) {
        this.session = session;
        this.factory = factory;
    }

    @Override
    public Object getResource() {
        return this;
    }

    @GET
    @Path("area-of-competence")
    @Produces(MediaType.APPLICATION_JSON)
    public String areaOfCompetence() throws Exception {
        AuthResult auth = new AppAuthManager.BearerTokenAuthenticator(session).authenticate();
        if (auth == null) {
            return "null";
        }
        List<String> codes = new OrganizationSync(session, session.getContext().getRealm(), factory.config())
                .organizationOf(auth.user()).map(OrganizationSync::area).orElse(List.of());
        if (codes.isEmpty()) {
            return "null";
        }
        GeoJsonWriter writer = new GeoJsonWriter();
        writer.setEncodeCRS(false);
        return writer.write(factory.areas().union(codes));
    }

    /** The areas an organization's area of competence is chosen from (admin console map) */
    @GET
    @Path("areas")
    @Produces(MediaType.APPLICATION_JSON)
    public String areas() throws Exception {
        return factory.areas().json;
    }

    @Override
    public void close() {
    }
}
