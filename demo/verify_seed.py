"""Read-only acceptance checks for the explicitly seeded native demo (no remote host)."""
import http.cookiejar
import json
import urllib.request
from typing import Any

opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

def request(method, path, body=None) -> Any:
    data = json.dumps(body).encode() if body is not None else None
    with opener.open(urllib.request.Request('http://127.0.0.1:8080/api' + path,
                     data=data, headers={'Content-Type': 'application/json'}, method=method), timeout=15) as response:
        raw = response.read()
        return json.loads(raw) if raw else None

request('POST', '/sessioni', {'email': 'cliente.demo@example.invalid', 'password': 'OutlyDemo1!'})
try:
    theater = request('GET', '/attivita/900001')
    assert theater['titolo'] == 'Laboratorio teatrale demo', 'Expected theater fixture, not legacy creative lab'
    assert theater['tipologiaAttivita'] == 'Arte'
    from datetime import date, datetime
    assert datetime.strptime(theater['data'], '%d/%m/%Y').date() > date.today()
    all_results = request('POST', '/attivita/ricerca', {})
    assert {900001, 900002, 900003} <= {r['attivita']['idAttivita'] for r in all_results}
    criteria = dict(citta='Salerno', budgetMax=20, tipologiaAttivita='Arte',
                    preferenzeSocialita='MEDIA', difficoltaTecnica='MEDIA', difficoltaFisica='MEDIA')
    def search(**changes):
        return request('POST', '/attivita/ricerca', dict(criteria, **changes))
    found = search()
    assert [r['attivita']['idAttivita'] for r in found] == [900001]
    assert found[0]['compatibilitaPercentuale'] == 100
    assert search(budgetMax=19) == []
    assert search(citta='Napoli') == []
    assert search(tipologiaAttivita='Natura') == []
    assert search(caratteristicheAccessibilita=['Interprete LIS']) == []
    assert search(caratteristicheAccessibilita=['Sedia a rotelle'])[0]['attivita']['idAttivita'] == 900001
    other_score = search(preferenzeSocialita='NESSUNA')
    assert other_score[0]['attivita']['idAttivita'] == 900001
    assert other_score[0]['compatibilitaPercentuale'] == 66.67
    print('PASS: 3 distinct fixtures; theater future date; budget/city/type/accessibility boundaries; score 100 -> 66.67.')
finally:
    request('DELETE', '/sessioni/corrente')
