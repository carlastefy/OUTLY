package it.unisa.outly.repository;

import android.content.Context;
import it.unisa.outly.dto.OrganizerDtos;
import it.unisa.outly.network.ApiClient;
import it.unisa.outly.network.ApiService;
import it.unisa.outly.network.SessionCookieJar;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class OrganizerRepository {
    public interface Result<T> {
        void onSuccess(T value);
        void onFailure(String message, boolean sessionExpired);
    }

    private final ApiService api;
    private final SessionCookieJar cookies;

    public OrganizerRepository(Context context) {
        this(ApiClient.getApiService(context), ApiClient.getCookieJar(context));
    }

    OrganizerRepository(ApiService api, SessionCookieJar cookies) {
        this.api = api;
        this.cookies = cookies;
    }

    public void submit(OrganizerDtos.Request request, Result<OrganizerDtos.Outcome> result) {
        execute(api.submitOrganizerRequest(request), result);
    }

    public void requests(Result<java.util.List<OrganizerDtos.Review>> result) {
        execute(api.getOrganizerRequests(), result);
    }

    public void evaluate(Long id, OrganizerDtos.Decision decision, Result<OrganizerDtos.Review> result) {
        execute(api.evaluateOrganizerRequest(id, decision), result);
    }

    public void ownActivities(Result<java.util.List<it.unisa.outly.dto.ActivitySummary>> result) {
        execute(api.getOwnActivities(), result);
    }

    public void create(it.unisa.outly.dto.ActivityWriteRequest data,
            Result<it.unisa.outly.dto.ActivityDetail> result) {
        execute(api.createActivity(data), result);
    }

    public void update(Long id, it.unisa.outly.dto.ActivityWriteRequest data,
            Result<it.unisa.outly.dto.ActivityDetail> result) {
        execute(api.updateActivity(id, data), result);
    }

    private <T> void execute(Call<T> call, Result<T> result) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> sent, Response<T> response) {
                if (response.isSuccessful() && response.body() != null) {
                    result.onSuccess(response.body());
                    return;
                }
                boolean expired = response.code() == 401;
                if (expired) {
                    cookies.clearSessionCookie();
                }
                if (response.errorBody() != null) {
                    response.errorBody().close();
                }
                String message = switch (response.code()) {
                    case 400 -> "Dati non validi: controlla tutti i campi e i formati.";
                    case 401 -> "La sessione è scaduta. Accedi di nuovo.";
                    case 403 -> "Non sei autorizzato a questa operazione.";
                    case 404 -> "La risorsa non esiste più. Aggiorna l'elenco.";
                    case 409 -> "Operazione in conflitto: aggiorna lo stato e verifica i vincoli.";
                    default -> "Operazione non riuscita. Riprova.";
                };
                result.onFailure(message, expired);
            }

            @Override
            public void onFailure(Call<T> sent, Throwable error) {
                result.onFailure("Errore di rete. Verifica la connessione e riprova.", false);
            }
        });
    }
}
