package it.unisa.outly;

import android.graphics.Color;
import com.google.gson.Gson;
import it.unisa.outly.dto.LoginResponse;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import org.junit.Test;
import org.mockito.MockedStatic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

public class AdminNavigationStateTest {
    @Test
    public void backCannotRenderAnAdminEntryForClient() throws Exception {
        try (MockedStatic<Color> colors = mockStatic(Color.class)) {
            MainActivity activity = activity();
            set(activity, "currentUser", new Gson().fromJson("{\"idUtente\":1,\"ruolo\":\"CLIENTE\"}", LoginResponse.class));
            Deque<String> history = new ArrayDeque<>();
            history.push("admin-requests");
            history.push("admin-edit");
            set(activity, "history", history);
            activity.onBackPressed();
            assertEquals("home", get(activity, "currentScreen"));
            assertTrue(history.isEmpty());
        }
    }

    @Test
    public void resetRemovesIdentityAndHistoryBeforeAnotherLogin() throws Exception {
        try (MockedStatic<Color> colors = mockStatic(Color.class)) {
            MainActivity activity = activity();
            set(activity, "currentUser", new Gson().fromJson("{\"idUtente\":1,\"ruolo\":\"AMMINISTRATORE\"}", LoginResponse.class));
            Deque<String> history = new ArrayDeque<>();
            history.push("admin");
            set(activity, "history", history);
            Method reset = MainActivity.class.getDeclaredMethod("resetSessionState");
            reset.setAccessible(true);
            reset.invoke(activity);
            assertNull(get(activity, "currentUser"));
            assertTrue(history.isEmpty());
            assertEquals("login", NavigationAccess.destination((LoginResponse) get(activity, "currentUser"), "admin"));
        }
    }

    private MainActivity activity() throws Exception {
        MainActivity activity = mock(MainActivity.class, CALLS_REAL_METHODS);
        set(activity, "history", new ArrayDeque<String>());
        set(activity, "userBookings", new ArrayList<>());
        return activity;
    }

    private Object get(Object target, String name) throws Exception {
        Field field = MainActivity.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private void set(Object target, String name, Object value) throws Exception {
        Field field = MainActivity.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
