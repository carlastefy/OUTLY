package it.unisa.outly.repository;

import it.unisa.outly.dto.OrganizerDtos;
import it.unisa.outly.network.ApiService;
import it.unisa.outly.network.SessionCookieJar;
import java.io.IOException;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.Test;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

public class OrganizerRepositoryTest {
    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void submissionOnlySucceedsAfterSuccessfulHttp() {
        Call call = mock(Call.class);
        ApiService api = mock(ApiService.class, invocation -> call);
        OrganizerDtos.Outcome saved = new OrganizerDtos.Outcome();
        saved.idRichiestaOrganizzatore = 42L;
        saved.stato = "IN_ATTESA_DI_VERIFICA";
        doAnswer(i -> {
            ((Callback) i.getArgument(0)).onResponse(call, Response.success(201, saved));
            return null;
        }).when(call).enqueue(any());
        OrganizerRepository.Result<OrganizerDtos.Outcome> result = mock(OrganizerRepository.Result.class);
        OrganizerDtos.Request request = new OrganizerDtos.Request();
        new OrganizerRepository(api, mock(SessionCookieJar.class)).submit(request, result);
        verify(api).submitOrganizerRequest(request);
        verify(result).onSuccess(saved);
        verify(result, never()).onFailure(anyString(), anyBoolean());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void decisionsUsePersistentRequestIdAndMandatoryReason() {
        Call call = mock(Call.class);
        ApiService api = mock(ApiService.class, invocation -> call);
        OrganizerRepository repository = new OrganizerRepository(api, mock(SessionCookieJar.class));
        OrganizerDtos.Decision decision = new OrganizerDtos.Decision("RIFIUTA", "Documento non leggibile");
        repository.evaluate(42L, decision, mock(OrganizerRepository.Result.class));
        verify(api).evaluateOrganizerRequest(42L, decision);
        org.junit.Assert.assertThrows(IllegalArgumentException.class,
                () -> new OrganizerDtos.Decision("APPROVA", " "));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void ownListAndWritesUseDedicatedEndpointsAndSelectedId() {
        Call call = mock(Call.class);
        ApiService api = mock(ApiService.class, invocation -> call);
        OrganizerRepository repository = new OrganizerRepository(api, mock(SessionCookieJar.class));
        repository.ownActivities(mock(OrganizerRepository.Result.class));
        verify(api).getOwnActivities();
        it.unisa.outly.dto.ActivityWriteRequest data = new it.unisa.outly.dto.ActivityWriteRequest();
        repository.create(data, mock(OrganizerRepository.Result.class));
        repository.update(91L, data, mock(OrganizerRepository.Result.class));
        verify(api).createActivity(data);
        verify(api).updateActivity(91L, data);
        repository.requests(mock(OrganizerRepository.Result.class));
        verify(api).getOrganizerRequests();
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void errorsAndNetworkFailureNeverReportSuccess() {
        for (int code : new int[]{400, 401, 403, 409, 500, 0}) {
            Call call = mock(Call.class);
            ApiService api = mock(ApiService.class, invocation -> call);
            SessionCookieJar cookies = mock(SessionCookieJar.class);
            doAnswer(i -> {
                Callback callback = i.getArgument(0);
                if (code == 0) {
                    callback.onFailure(call, new IOException("offline"));
                } else {
                    callback.onResponse(call, Response.error(code,
                            ResponseBody.create(MediaType.get("application/json"), "{}")));
                }
                return null;
            }).when(call).enqueue(any());
            OrganizerRepository.Result result = mock(OrganizerRepository.Result.class);
            new OrganizerRepository(api, cookies).submit(new OrganizerDtos.Request(), result);
            verify(result, never()).onSuccess(any());
            verify(result).onFailure(anyString(), eq(code == 401));
            if (code == 401) {
                verify(cookies).clearSessionCookie();
            } else {
                verify(cookies, never()).clearSessionCookie();
            }
        }
    }
}
