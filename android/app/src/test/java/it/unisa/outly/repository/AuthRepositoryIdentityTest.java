package it.unisa.outly.repository;

import java.lang.reflect.Field;
import java.io.IOException;
import it.unisa.outly.network.ApiService;
import it.unisa.outly.network.SessionCookieJar;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.Test;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class AuthRepositoryIdentityTest {
    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void forbiddenIsFailureNeverAdministrator() throws Exception {
        Call call = mock(Call.class);
        doAnswer(invocation -> {
            Callback callback = invocation.getArgument(0);
            callback.onResponse(call, Response.error(403,
                    ResponseBody.create(MediaType.get("application/json"), "{}")));
            return null;
        }).when(call).enqueue(any());
        AuthRepository repository = repository(call);
        AuthRepository.ResultCallback callback = mock(AuthRepository.ResultCallback.class);
        repository.checkSession(callback);
        verify(callback, never()).onSuccess(any());
        verify(callback).onFailure(anyString(), anyBoolean());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void networkFailureNeverRestoresPrivileges() throws Exception {
        Call call = mock(Call.class);
        doAnswer(invocation -> {
            Callback callback = invocation.getArgument(0);
            callback.onFailure(call, new IOException("offline"));
            return null;
        }).when(call).enqueue(any());
        AuthRepository repository = repository(call);
        AuthRepository.ResultCallback callback = mock(AuthRepository.ResultCallback.class);
        repository.checkSession(callback);
        verify(callback, never()).onSuccess(any());
        verify(callback).onFailure(anyString(), anyBoolean());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void logoutClearsLocalCookieEvenWhenOffline() throws Exception {
        Call call = mock(Call.class);
        doAnswer(invocation -> {
            Callback callback = invocation.getArgument(0);
            callback.onFailure(call, new IOException("offline"));
            return null;
        }).when(call).enqueue(any());
        AuthRepository repository = repository(call);
        AuthRepository.ResultCallback callback = mock(AuthRepository.ResultCallback.class);
        repository.logout(callback);
        Field field = AuthRepository.class.getDeclaredField("cookieJar");
        field.setAccessible(true);
        verify((SessionCookieJar) field.get(repository)).clearSessionCookie();
        verify(callback, never()).onSuccess(any());
        verify(callback).onFailure(anyString(), anyBoolean());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void explicitIdentityIsRestoredForAllKnownRoles() throws Exception {
        for (String role : new String[]{"CLIENTE", "ORGANIZZATORE", "AMMINISTRATORE"}) {
            it.unisa.outly.dto.LoginResponse identity = new com.google.gson.Gson().fromJson(
                    "{\"idUtente\":1,\"ruolo\":\"" + role + "\"}", it.unisa.outly.dto.LoginResponse.class);
            Call call = mock(Call.class);
            doAnswer(invocation -> {
                Callback callback = invocation.getArgument(0);
                callback.onResponse(call, Response.success(identity));
                return null;
            }).when(call).enqueue(any());
            AuthRepository repository = repository(call);
            AuthRepository.ResultCallback callback = mock(AuthRepository.ResultCallback.class);
            repository.checkSession(callback);
            verify(callback).onSuccess(identity);
            verify(callback, never()).onFailure(anyString(), anyBoolean());
            Field field = AuthRepository.class.getDeclaredField("apiService");
            field.setAccessible(true);
            ApiService service = (ApiService) field.get(repository);
            verify(service).getCurrentIdentity();
            verify(service, never()).getCurrentUser();
        }
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void invalidIdentityAndServerErrorsNeverGrantAccess() throws Exception {
        Object[] responses = {Response.success(null), Response.success(new it.unisa.outly.dto.LoginResponse()),
                Response.success(new com.google.gson.Gson().fromJson("{\"idUtente\":1,\"ruolo\":\"UNKNOWN\"}",
                        it.unisa.outly.dto.LoginResponse.class)),
                Response.error(401, ResponseBody.create(MediaType.get("application/json"), "{}")),
                Response.error(500, ResponseBody.create(MediaType.get("application/json"), "{}"))};
        for (Object response : responses) {
            Call call = mock(Call.class);
            doAnswer(invocation -> {
                Callback callback = invocation.getArgument(0);
                callback.onResponse(call, (Response) response);
                return null;
            }).when(call).enqueue(any());
            AuthRepository repository = repository(call);
            AuthRepository.ResultCallback callback = mock(AuthRepository.ResultCallback.class);
            repository.checkSession(callback);
            verify(callback, never()).onSuccess(any());
            verify(callback).onFailure(anyString(), anyBoolean());
            if (((Response) response).code() == 401) {
                Field field = AuthRepository.class.getDeclaredField("cookieJar");
                field.setAccessible(true);
                verify((SessionCookieJar) field.get(repository)).clearSessionCookie();
                verify(callback).onFailure(anyString(), org.mockito.ArgumentMatchers.eq(true));
            }
        }
    }

    private AuthRepository repository(Call<?> call) throws Exception {
        ApiService service = mock(ApiService.class, invocation -> call);
        SessionCookieJar cookies = mock(SessionCookieJar.class);
        when(cookies.hasSessionCookie(any())).thenReturn(true);
        AuthRepository repository = mock(AuthRepository.class, CALLS_REAL_METHODS);
        set(repository, "apiService", service);
        set(repository, "cookieJar", cookies);
        set(repository, "sessionUrl", HttpUrl.get("http://localhost/api/sessioni/corrente"));
        set(repository, "gson", new com.google.gson.Gson());
        return repository;
    }

    private void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
