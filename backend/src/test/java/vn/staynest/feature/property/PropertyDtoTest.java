package vn.staynest.feature.property;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import vn.staynest.feature.partneraccount.Partner;
import vn.staynest.feature.property.dto.PropertyResponse;
import static org.junit.jupiter.api.Assertions.*;

class PropertyDtoTest {
    static ValidatorFactory factory;
    static Validator validator;
    static Class<?> requestType;

    @BeforeAll static void setup() throws Exception {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
        try {
            requestType = Class.forName("vn.staynest.feature.property.dto.CreatePropertyRequest");
        } catch (ClassNotFoundException ex) {
            requestType = Class.forName("vn.staynest.feature.property.CreatePropertyRequest");
        }
    }
    @AfterAll static void close() { factory.close(); }

                                                                                                  
    Object request(Long partnerId, BigDecimal latitude, BigDecimal longitude) throws Exception {
        var values = new HashMap<String, Object>();
        values.put("partnerId", partnerId);
        values.put("name", "StayNest");
        values.put("propertyType", Property.PropertyType.VILLA);
        values.put("city", "Da Lat");
        values.put("address", "12 Nguyen Van Troi");
        values.put("latitude", latitude);
        values.put("longitude", longitude);
        var components = requestType.getRecordComponents();
        var types = Arrays.stream(components).map(c -> c.getType()).toArray(Class<?>[]::new);
        var args = Arrays.stream(components).map(c -> values.get(c.getName())).toArray();
        return requestType.getDeclaredConstructor(types).newInstance(args);
    }

    @Test void requestContractIncludesCityAndUsesDtoPackage() {
        assertAll("Request contract",
                () -> assertEquals("vn.staynest.feature.property.dto.CreatePropertyRequest", requestType.getName()),
                () -> assertTrue(Arrays.stream(requestType.getRecordComponents()).anyMatch(c -> c.getName().equals("city")),
                        "CreatePropertyRequest is missing city"));
    }

    @Test void addressAccepts500CharactersButRejects501() {
        assertTrue(validator.validateValue(requestType, "address", "A".repeat(500)).isEmpty(),
                "address must allow up to 500 characters");
        assertFalse(validator.validateValue(requestType, "address", "A".repeat(501)).isEmpty());
    }

    @Test void optionalInputsAndPositiveNonexistentPartnerIdCanPassDto() throws Exception {
        assertTrue(validator.validate(request(null, null, null)).isEmpty());
        assertTrue(validator.validate(request(999L, null, null)).isEmpty());
    }

    @Test void scalarBoundsAndRequiredValuesAreValidated() throws Exception {
        for (String field : new String[] {"name", "address"}) {
            assertFalse(validator.validateValue(requestType, field, " ").isEmpty());
        }
        assertFalse(validator.validateValue(requestType, "propertyType", null).isEmpty());
        assertFalse(validator.validate(request(0L, null, null)).isEmpty());
        for (byte stars : new byte[] {0, 6}) {
            assertFalse(validator.validateValue(requestType, "starRating", stars).isEmpty());
        }
        assertTrue(validator.validateValue(requestType, "starRating", null).isEmpty());
        assertFalse(validator.validateValue(requestType, "description", "A".repeat(10001)).isEmpty());
    }

    @Test void coordinatesArePairedBoundedAndLimitedInPrecision() throws Exception {
        assertFalse(validator.validate(request(null, BigDecimal.ZERO, null)).isEmpty());
        assertFalse(validator.validate(request(null, null, BigDecimal.ZERO)).isEmpty());
        assertTrue(validator.validate(request(null, new BigDecimal("-90"), new BigDecimal("180"))).isEmpty());
        assertFalse(validator.validate(request(null, new BigDecimal("90.0000001"), BigDecimal.ZERO)).isEmpty());
        assertFalse(validator.validate(request(null, BigDecimal.ZERO, new BigDecimal("-180.0000001"))).isEmpty());
        assertFalse(validator.validate(request(null, new BigDecimal("1.12345678"), BigDecimal.ZERO)).isEmpty());
    }

    @Test void helperIsHiddenFromJsonAndRoundTripValidates() throws Exception {
        var mapper = new JsonMapper();
        String json = mapper.writeValueAsString(request(null, null, null));
        assertFalse(json.contains("coordinatesComplete"));
        assertTrue(validator.validate(mapper.readValue(json, requestType)).isEmpty());
    }

    @Test void responseKeepsCoordinatesSeparateAndHidesInternalData() throws Exception {
        Partner partner = new Partner();
        partner.setId(7L);
        Property p = new Property();
        p.setPartner(partner);
        p.setPropertyType(Property.PropertyType.VILLA);
        p.setStatus(Property.PropertyStatus.PENDING);
        p.setLongitude(new BigDecimal("108.4583132"));
        p.setDescription("Description, not a coordinate");
        p.setModerationNote("Internal note");
        var result = PropertyResponse.fromEntity(p);
        assertEquals(7L, result.partnerId());
        assertEquals(new BigDecimal("108.4583132"), result.longitude());
        assertEquals("Description, not a coordinate", result.description());
        String json = new JsonMapper().writeValueAsString(result);
        assertFalse(json.contains("moderationNote"));
        assertFalse(json.contains("Internal note"));
        assertFalse(json.contains("passwordHash"));
        assertEquals(Property.PropertyStatus.PENDING, p.getStatus());
    }
}
