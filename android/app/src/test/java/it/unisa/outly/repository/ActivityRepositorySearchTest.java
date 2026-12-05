package it.unisa.outly.repository;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import it.unisa.outly.dto.ActivitySearchRequest;
import it.unisa.outly.dto.ActivitySearchResult;
import it.unisa.outly.dto.ActivitySummary;
import it.unisa.outly.network.ApiService;
import it.unisa.outly.network.SessionCookieJar;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ActivityRepositorySearchTest {
    private ApiService apiService;
    private SessionCookieJar cookieJar;
    private ActivityRepository repository;
    private Call<List<ActivitySearchResult>> call;

    @Before
    @SuppressWarnings("unchecked")
    public void setUp() {
        apiService = mock(ApiService.class);
        cookieJar = mock(SessionCookieJar.class);
        repository = new ActivityRepository(apiService, cookieJar);
        call = mock(Call.class);
    }

    @Test
    public void tc1_9SearchWithMatchingResultsReturnsActivities() {
        ActivitySearchRequest request = matchingRequest();
        ActivitySearchResult result = matchingActivity();
        List<ActivitySearchResult> results = Collections.singletonList(result);
        ActivityRepository.SearchResultCallback callback =
                mock(ActivityRepository.SearchResultCallback.class);
        when(apiService.searchActivities(request)).thenReturn(call);
        respondWith(results);

        repository.searchActivities(request, callback);

        verify(apiService).searchActivities(request);
        verify(callback).onSuccess(same(results));
        verify(callback, never()).onFailure(anyString(), anyBoolean());
        verifyNoInteractions(cookieJar);
    }

    @Test
    public void tc2_0SearchWithoutMatchingActivitiesReturnsEmptyResults() {
        ActivitySearchRequest request = matchingRequest();
        List<ActivitySearchResult> results = Collections.emptyList();
        ActivityRepository.SearchResultCallback callback =
                mock(ActivityRepository.SearchResultCallback.class);
        when(apiService.searchActivities(request)).thenReturn(call);
        respondWith(results);

        repository.searchActivities(request, callback);

        verify(apiService).searchActivities(request);
        verify(callback).onSuccess(same(results));
        verify(callback, never()).onFailure(anyString(), anyBoolean());
        verifyNoInteractions(cookieJar);
    }

    @Test
    public void tc2_1SearchNetworkFailureReportsFailureWithoutExpiringSession() {
        ActivitySearchRequest request = matchingRequest();
        ActivityRepository.SearchResultCallback callback =
                mock(ActivityRepository.SearchResultCallback.class);
        when(apiService.searchActivities(request)).thenReturn(call);
        doAnswer(invocation -> {
            Callback<List<ActivitySearchResult>> apiCallback = invocation.getArgument(0);
            apiCallback.onFailure(call, new IOException("Connection unavailable"));
            return null;
        }).when(call).enqueue(any());

        repository.searchActivities(request, callback);

        verify(apiService).searchActivities(request);
        verify(callback).onFailure("Errore di rete durante la ricerca delle attività.", false);
        verify(callback, never()).onSuccess(any());
        verifyNoInteractions(cookieJar);
    }

    private void respondWith(List<ActivitySearchResult> results) {
        doAnswer(invocation -> {
            Callback<List<ActivitySearchResult>> apiCallback = invocation.getArgument(0);
            apiCallback.onResponse(call, Response.success(results));
            return null;
        }).when(call).enqueue(any());
    }

    private ActivitySearchRequest matchingRequest() {
        return new ActivitySearchRequest(new BigDecimal("25.00"), "Vietri sul Mare", "SA",
                Collections.singleton("Sedia a rotelle"), "arte", "medio", "nessuna",
                "nessuna");
    }

    private ActivitySearchResult matchingActivity() {
        ActivitySummary activity = new ActivitySummary();
        activity.idAttivita = 1L;
        activity.titolo = "Laboratorio di ceramica";
        activity.luogo = new ActivitySummary.Luogo();
        activity.luogo.indirizzo = "Corso Umberto I 12";
        activity.luogo.citta = "Vietri sul Mare";
        activity.luogo.provincia = "SA";

        ActivitySearchResult result = new ActivitySearchResult();
        result.attivita = activity;
        result.compatibilitaPercentuale = new BigDecimal("100.00");
        return result;
    }
}
