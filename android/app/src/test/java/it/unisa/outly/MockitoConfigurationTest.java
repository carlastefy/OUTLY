package it.unisa.outly;

import static org.junit.Assert.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.Test;

public class MockitoConfigurationTest {
    @Test
    public void createsMockWithoutInteractions() {
        Runnable runnable = mock(Runnable.class);

        assertNotNull(runnable);
        verifyNoInteractions(runnable);
    }
}
