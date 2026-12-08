package it.unisa.outly.network;

import it.unisa.outly.BuildConfig;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ApiClientConfigurationTest {
    @Test
    public void baseUrlUsesBuildConfiguration() {
        assertEquals(BuildConfig.OUTLY_BASE_URL, ApiClient.BASE_URL);
    }
}
