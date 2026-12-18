package org.georchestra.keycloak.organization;

import org.keycloak.Config;
import org.keycloak.events.EventListenerProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.services.resource.RealmResourceProvider;
import org.keycloak.services.resource.RealmResourceProviderFactory;

/**
 * Realm resource "georchestra" ({@link AreaOfCompetenceResource}).
 * <p>
 * Options ({@code --spi-realm-restapi-extension--georchestra--<option>=<value>}):
 * <ul>
 * <li>{@code areas-url}: GeoJSON feature collection of the areas (the console's {@code AreasUrl})
 * <li>{@code areas-key}: feature property holding the code of an area (default {@code INSEE_COM})
 * <li>{@code areas-name}: feature property holding its name (default {@code NOM_COM_M})
 * <li>{@code areas-group}: feature property grouping areas, e.g. a department (default {@code INSEE_DEP})
 * </ul>
 */
public class AreaOfCompetenceResourceFactory implements RealmResourceProviderFactory {

    private String areasUrl;
    private String areasKey;
    private String areasName;
    private String areasGroup;
    private KeycloakSessionFactory sessionFactory;
    private Areas areas;

    @Override
    public RealmResourceProvider create(KeycloakSession session) {
        return new AreaOfCompetenceResource(session, this);
    }

    /** Loaded at the first request */
    synchronized Areas areas() throws Exception {
        if (areas == null) {
            areas = new Areas(areasUrl, areasKey, areasName, areasGroup);
        }
        return areas;
    }

    /** Same organizations as the event listener */
    OrganizationSync.Config config() {
        return ((OrganizationEventListenerProviderFactory) sessionFactory
                .getProviderFactory(EventListenerProvider.class, OrganizationEventListenerProviderFactory.ID)).config();
    }

    @Override
    public void init(Config.Scope scope) {
        areasUrl = scope.get("areas-url");
        areasKey = scope.get("areas-key", "INSEE_COM");
        areasName = scope.get("areas-name", "NOM_COM_M");
        areasGroup = scope.get("areas-group", "INSEE_DEP");
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        sessionFactory = factory;
    }

    @Override
    public void close() {
    }

    @Override
    public String getId() {
        return "georchestra";
    }
}
