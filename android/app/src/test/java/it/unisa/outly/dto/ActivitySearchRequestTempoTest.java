package it.unisa.outly.dto;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class ActivitySearchRequestTempoTest {
    private final Gson gson = new Gson();

    @Test
    public void availableMinutesAreSerializedAsAnInteger() {
        ActivitySearchRequest request = new ActivitySearchRequest(null, null, null,
                Collections.emptySet(), null, null, null, null, 90);
        JsonObject json = gson.toJsonTree(request).getAsJsonObject();
        assertEquals(90, json.get("minutiDisponibili").getAsInt());
        assertEquals("90", json.get("minutiDisponibili").toString());
    }

    @Test
    public void legacyRequestOmitsTimeInsteadOfSendingZero() {
        ActivitySearchRequest request = new ActivitySearchRequest(null, null, null,
                Collections.emptySet(), null, null, null, null);
        assertFalse(gson.toJsonTree(request).getAsJsonObject().has("minutiDisponibili"));
    }
}
