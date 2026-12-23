package org.georchestra.keycloak.organization;

import java.util.Collection;
import java.util.Objects;

import org.keycloak.models.UserModel;
import org.keycloak.userprofile.AttributeContext;
import org.keycloak.userprofile.UserProfileAttributeValidationContext;
import org.keycloak.userprofile.UserProfileContext;
import org.keycloak.validate.SimpleValidator;
import org.keycloak.validate.ValidationContext;
import org.keycloak.validate.ValidationError;
import org.keycloak.validate.ValidatorConfig;

/**
 * The organization is chosen once (registration, identity provider first login), then only an
 * administrator can change it.
 */
public class OrganizationLockedValidator implements SimpleValidator {

    public static final String ID = "georchestra-organization-locked";

    public static final String MESSAGE = "organizationLocked";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public ValidationContext validate(Object input, String inputHint, ValidationContext context,
            ValidatorConfig config) {
        if (context instanceof UserProfileAttributeValidationContext) {
            check(input, inputHint, (UserProfileAttributeValidationContext) context);
        }
        return context;
    }

    private void check(Object input, String inputHint, UserProfileAttributeValidationContext context) {
        AttributeContext attributeContext = context.getAttributeContext();
        UserProfileContext profileContext = attributeContext.getContext();
        UserModel user = attributeContext.getUser();
        if (user == null || profileContext.isAdminContext() || profileContext == UserProfileContext.REGISTRATION
                || profileContext == UserProfileContext.IDP_REVIEW) {
            return;
        }
        String current = user.getFirstAttribute(attributeContext.getAttribute().getKey());
        if (current == null || current.isBlank()) {
            return;
        }
        if (!Objects.equals(current, first(input))) {
            context.addError(new ValidationError(ID, inputHint, MESSAGE));
        }
    }

    private static String first(Object input) {
        if (input instanceof Collection) {
            return ((Collection<?>) input).stream().filter(Objects::nonNull).map(Object::toString)
                    .filter(s -> !s.isBlank()).findFirst().orElse(null);
        }
        return input == null || input.toString().isBlank() ? null : input.toString();
    }
}
