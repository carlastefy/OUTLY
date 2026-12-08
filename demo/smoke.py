"""Explicit, repeatable HTTP integration smoke against the local synthetic demo only."""
import http.cookiejar
import json
import urllib.request
from typing import Any

opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

def request(method, path, body=None) -> Any:
    data = json.dumps(body).encode() if body is not None else (b'' if method == 'POST' else None)
    response = opener.open(urllib.request.Request('http://127.0.0.1:8080/api' + path, data=data,
                           headers={'Content-Type': 'application/json'}, method=method), timeout=15)
    raw = response.read()
    result = json.loads(raw) if raw else None
    print(method, path, response.status)
    return result

identity = request('POST', '/sessioni', {'email': 'cliente.demo@example.invalid', 'password': 'OutlyDemo1!'})
assert identity['ruolo'] == 'CLIENTE'
request('GET', '/utenti/me')
results = request('POST', '/attivita/ricerca', {'citta': 'Salerno', 'tipologiaAttivita': 'Arte'})
assert results, 'Missing synthetic activity'
detail = request('GET', '/attivita/900001')
assert detail['titolo'] == 'Laboratorio teatrale demo'
booking = request('POST', '/attivita/900001/prenotazioni')
assert booking['stato'] == 'CONFERMATA'
request('GET', '/attivita/900001/prenotazioni')
cancelled = request('DELETE', '/prenotazioni/' + str(booking['idPrenotazione']))
assert cancelled['stato'] == 'ANNULLATA'
request('DELETE', '/sessioni/corrente')
print('PASS: real login/search/detail/booking/participants/cancellation/logout, native local DB.')
