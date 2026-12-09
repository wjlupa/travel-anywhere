# Plan testów Travel Anywhere

## W skrócie

| Rodzaj | Folder | Narzędzia | Ile | Co musi działać | Token Sabre |
|---|---|---|---|---|---|
| Unit BE | `travel-anywhere-be/src/test/java` | JUnit 5 + AssertJ | 3 | nic | nie |
| Unit UI | `travel-anywhere-ui` (`*.test.ts(x)`) | Vitest + React Testing Library | 3 | nic | nie |
| API BE | `travel-anywhere-be-qa` | TestNG + REST Assured | 4 | BE | nie |
| Integracyjne UI | `travel-anywhere-ui-qa` | Playwright + `page.route` | 5 | UI | nie |
| E2E (systemowe) | `travel-anywhere-ui-qa` | Playwright | 3 | UI + BE + Sabre cert | **tak** |

## Zasady

<details>
<summary><b>Unit testy piszemy obok kodu, w <code>travel-anywhere-be</code> i <code>travel-anywhere-ui</code>. Testy API i E2E zostają w modułach <code>-qa</code>.</b></summary>

- Unit testy potrzebują dostępu do klas i komponentów i powinny działać w tym samym buildzie (`mvn test`, `npm test`) bez uruchamiania aplikacji. Autor zmiany dostaje wtedy wynik w kilka sekund.
- Moduły `-qa` testują działającą aplikację z zewnątrz, tak jak klient API albo użytkownik. Należą do osobnych zespołów, więc nie mieszamy ich z kodem produkcyjnym.
- BE ma już `spring-boot-starter-test` w `pom.xml` (JUnit 5, AssertJ, Mockito, MockMvc), więc wystarczy założyć `src/test/java`. UI wymaga dodania Vitesta i React Testing Library do `devDependencies`. Wybraliśmy Vitest, bo z TS/ESM w Next 15 ma mniej konfiguracji niż Jest.
- Testy w `be-qa` nazywamy **API**, a nie integracyjnymi. Uderzają w uruchomiony serwer po HTTP, więc to black-box BE. Prawdziwe testy integracyjne w procesie (`@WebMvcTest` + MockMvc w `travel-anywhere-be`) byłyby szybsze, ale `be-qa` już istnieje i działa, więc nie dublujemy pracy.

</details>

<details>
<summary><b>E2E używają prawdziwego Sabre (środowisko cert) i tokenu ATK. Nie stubujemy Sabre w E2E.</b></summary>

- Test systemowy z definicji sprawdza cały system razem z zależnością zewnętrzną. Stub Sabre zamieniłby go w kolejny test integracyjny UI.
- Obecne `BasicTests` i `FilterTests` już działają w ten sposób i przechodzą.
- Koszty: token trzeba ręcznie wygenerować (jest ważny około tygodnia), a wyniki z Sabre mogą się zmieniać w czasie. Przy ręcznym uruchamianiu przez dwie osoby to akceptowalne.
- Token podajemy przez `-DatkToken=...`. Nie trafia do repozytorium.

</details>

<details>
<summary><b>Rekomendacja na przyszłość: przy regularnym CI potrzebne jest automatyczne dostarczanie tokenu. Nie robimy tego w ramach projektu.</b></summary>

Gdyby ktoś chciał regularnie uruchamiać testy i utrzymywać to repozytorium, ręcznie wklejany, tygodniowy token przestaje wystarczać. Opcje, od najprostszej:

1. Sekret w CI (np. login i hasło do `/v2/auth/token`), z którego job przed testami generuje świeży token i przekazuje go jako `atkToken`.
2. Wspólny provider tokenów dla developerów, który ustawia zmienną środowiskową, żeby nikt nie generował tokenu ręcznie.
3. Stubowanie Sabre także w części E2E, jeżeli niedeterministyczne wyniki z cert zaczną powodować fałszywe awarie.

</details>

<details>
<summary><b>Integracyjne UI mockują HTTP przez <code>page.route</code> i nie potrzebują tokenu ani BE.</b></summary>

- Mock nie jest tu optymalizacją pod CI. Stanów błędu (błąd Sabre, błąd BE, pusta odpowiedź) nie da się wywołać na żądanie na prawdziwych usługach.
- UI wysyła wszystkie żądania z przeglądarki (komponenty `"use client"`, axios), więc `page.route` przechwytuje zarówno Sabre, jak i `localhost:8080`.
- Logowanie ATK zapisuje token w cookie bez weryfikacji, więc w tych testach wystarczy dowolny string.

</details>

<details>
<summary><b>Testy, które padają przez defekt aplikacji, zostają i są oznaczone jako <code>known-failure</code>.</b></summary>

- Test dokumentuje defekt. Wyłączenie go (`enabled = false`) albo odwrócenie wyniku (`expectedExceptions`) ukryłoby problem.
- Oznaczenie: komentarz `// KNOWN FAILURE: <powód>`, a w `@Test` `groups = "known-failure"` i `description = "KNOWN FAILURE: ..."`. Przy data providerze do osobnej metody przenosimy tylko przypadki, które padają.
- Uruchomienie bez nich: `mvn test -DexcludedGroups=known-failure`.

</details>

<details>
<summary><b>Każdy test tworzy własne dane: unikalny email i daty liczone względem dzisiaj.</b></summary>

- BE trzyma rezerwacje w pamięci, więc stan przechodzi między testami aż do restartu BE. Ten sam email z nakładającymi się datami zwraca 409.
- Stałe daty (np. z 2025) po jakimś czasie stają się przeszłe i walidator je odrzuca. Tak właśnie przestały działać pierwsze testy API.
- E2E uruchamiamy na świeżo zrestartowanym BE. Bez restartu lokator `.hotelName` w `shouldCreateBooking` trafia w kilka rezerwacji (strict mode violation).

</details>

## Przypadki testowe

### Unit BE (`travel-anywhere-be`)

<details>
<summary><b>1. <code>BookingValidator</code>: konflikt rezerwacji dla tego samego emaila daje 409, rezerwacje rozłączne przechodzą.</b></summary>

- To najważniejsza logika biznesowa w BE, a do tej pory była sprawdzana tylko przez API.
- Do sprawdzenia: nakładające się daty, rozłączne daty, inny email z tymi samymi datami i **wspólny dzień graniczny** (wyjazd = przyjazd). Obecnie wspólny dzień jest traktowany jako konflikt. Patrz defekt 6.

</details>

<details>
<summary><b>2. <code>FutureOrCurrentDateValidator</code> i <code>FutureDateValidator</code>: granica „dziś”.</b></summary>

- Jeden test na oba walidatory, bo różnią się tylko traktowaniem dzisiejszej daty.
- Do sprawdzenia: wczoraj, dziś, jutro i niepoprawny format.
- Wartością jest tu precyzja granicy, której przez API nie da się sprawdzić deterministycznie, np. tuż przed północą.

</details>

<details>
<summary><b>3. <code>EndDateAfterStartDateValidator</code>: koniec po początku.</b></summary>

Do sprawdzenia: koniec po początku (OK), ta sama data, koniec przed początkiem i niepoprawny format.

</details>

### Unit UI (`travel-anywhere-ui`)

<details>
<summary><b>1. Schemat Zod formularza rezerwacji: granice liczby gości, wymagane pola, email.</b></summary>

- Czysta funkcja, najtańszy test w UI.
- Do sprawdzenia: 1 i 10 gości (OK), 0 i 11 (błąd), brak wymaganych pól, niepoprawny email.

</details>

<details>
<summary><b>2. <code>Location</code>: renderuje tylko dostępne pola, a przycisk Order pokazuje wyłącznie dla hotelu.</b></summary>

Komponent prezentacyjny bez sieci i mapy, więc idealny do React Testing Library.

</details>

<details>
<summary><b>3. <code>LoginPanel</code>: przełącznik „use ATK” zmienia zestaw pól.</b></summary>

- Testujemy tylko przełączanie pól.
- Logowanie z nawigacją i zapisem cookie wymagałoby mockowania `next/navigation` i `react-cookie`, czyli dużo setupu jak na unit test. To pokrywa E2E 1.

</details>

### API BE (`travel-anywhere-be-qa`)

<details>
<summary><b>1. Poprawny <code>POST /booking</code> zwraca sukces z identyfikatorem, a <code>GET /booking</code> zawiera nową rezerwację.</b></summary>

Happy path i podstawowy kontrakt HTTP.

</details>

<details>
<summary><b>2. Brakujące pola, niepoprawny email albo niepoprawne daty dają 400, a rezerwacja nie jest zapisywana.</b></summary>

- Walidacja Bean Validation z wygenerowanego modelu działa tylko w działającym Springu, dlatego testujemy ją na tym poziomie.
- Pusty email (`""`) jest akceptowany. To defekt oznaczony jako `known-failure`.

</details>

<details>
<summary><b>3. Liczba gości: 1 i 10 dają sukces, 0 i 11 dają 400.</b></summary>

Wartości graniczne zakresu ze specyfikacji OpenAPI.

</details>

<details>
<summary><b>4. Nakładająca się rezerwacja dla tego samego emaila daje 409, a <code>GET ?name=</code> filtruje wyniki (brak dopasowań daje pustą listę).</b></summary>

- Test unit sprawdza logikę konfliktu, a ten test sprawdza, że trafia ona do odpowiedzi HTTP jako 409 z komunikatem.
- Test wymaga unikalnych danych, bo stan BE jest współdzielony.

</details>

### Integracyjne UI (`travel-anywhere-ui-qa`, mocki HTTP)

<details>
<summary><b>1. Kliknięcie mapy wysyła do Sabre klikniętą pozycję i pokazuje wyniki z markerem.</b></summary>

Mock pozwala sprawdzić treść żądania (współrzędne), czego test na prawdziwym Sabre nie zweryfikuje.

</details>

<details>
<summary><b>2. Zmiana kategorii aktualizuje listę i markery. Hotel ma przycisk Order, pozostałe kategorie go nie mają.</b></summary>

Stała odpowiedź z mocka daje powtarzalną liczbę wyników w każdej kategorii.

</details>

<details>
<summary><b>3. Pusta odpowiedź Sabre pokazuje „No results found…”, a błąd Sabre pokazuje komunikat błędu.</b></summary>

Tych stanów nie da się wywołać na prawdziwym Sabre na żądanie.

</details>

<details>
<summary><b>4. Niepoprawny formularz nie wysyła POST, a błąd BE pokazuje komunikat i nie kasuje wpisanych danych.</b></summary>

Mock `localhost:8080` zwraca 400 albo 409, a test sprawdza, że nie wyszło żadne żądanie przy niepoprawnym formularzu.

</details>

<details>
<summary><b>5. Widok Bookings: pusta lista pokazuje stan pusty, a błąd BE pokazuje komunikat.</b></summary>

W pierwotnym planie ten scenariusz był w E2E. Przenieśliśmy go tutaj, bo wymaga mocka albo wyłączenia BE, więc nie jest testem całego systemu.

</details>

### E2E (`travel-anywhere-ui-qa`, prawdziwy Sabre i BE)

<details>
<summary><b>1. Logowanie ATK udostępnia wyszukiwanie i link Bookings, a bez logowania Bookings nie pokazuje danych. Druga część to <code>known-failure</code>.</b></summary>

- Wymagania deklarują ochronę danych, ale UI nie wymusza logowania na `/bookings` (defekt 2), więc ta asercja padnie. Oznaczamy ją od razu.
- Ten scenariusz pokrywa też logowanie, które pominęliśmy w unit teście `LoginPanel`.

</details>

<details>
<summary><b>2. Wyszukanie, filtr na hotele i przejście przyciskiem Order do formularza wybranego hotelu.</b></summary>

Główna ścieżka użytkownika. Część pokrywa już `FilterTests`, więc go rozbudowujemy.

</details>

<details>
<summary><b>3. Wypełnienie i wysłanie rezerwacji, która potem pojawia się na stronie Bookings.</b></summary>

- Jedyny test, który sprawdza prawdziwy kontrakt UI–BE.
- Rozbudowujemy istniejący `BasicTests.shouldCreateBooking`. Lokator powinien szukać konkretnej rezerwacji (unikalny email), a nie pierwszego `.hotelName`, wtedy test przestanie zależeć od restartu BE.

</details>

## Podział pracy

| Wojtek (BE): 9 | Marcin (UI): 9 |
|---|---|
| 3 × unit BE | 3 × unit UI |
| 4 × API BE | 5 × integracyjne UI |
| E2E 1: logowanie i ochrona Bookings | E2E 2: wyszukiwanie, filtr, Order |
| E2E 3: rezerwacja i widok Bookings (rozbudowa istniejącego) | |

<details>
<summary>Dlaczego taki podział</summary>

- Każdy pracuje w jednym stosie (Java albo TypeScript plus Playwright) i jest właścicielem swojego modułu `-qa`.
- Obie osoby mają po 9 scenariuszy. Marcin ma o jeden test integracyjny więcej, bo scenariusz Bookings przeszedł z E2E. Wojtek ma za to dwa E2E, w tym jeden do rozbudowy, a nie pisania od zera.

</details>

## Zaobserwowane rozbieżności (do zgłoszenia jako defekty)

<details>
<summary><b>7 rozbieżności między wymaganiami a implementacją. Rozwiń, żeby zobaczyć listę.</b></summary>

1. `Location` nie renderuje pola Country, chociaż wymagają go wymagania projektu.
2. Logowanie ATK zapisuje token bez weryfikacji, a `/bookings` nie wymaga uwierzytelnienia. Wymagania deklarują ochronę rezerwacji i danych użytkownika.
3. Wymaganie Location Search mówi o przyciskach radiowych, a UI renderuje checkboxy (`Form.Check`). Trzeba ustalić, czy wybór wielu kategorii jest zamierzony.
4. Widok Bookings nie pokazuje statusu rezerwacji, chociaż wymaganie go wymienia.
5. BE trzyma rezerwacje tylko w pamięci (znikają po restarcie), a API nie uwierzytelnia dostępu.
6. Walidator konfliktów traktuje wspólny dzień graniczny (wyjazd = przyjazd) jako nakładanie się. Trzeba doprecyzować semantykę pobytów.
7. Pusty email (`""`) przechodzi walidację BE, chociaż pole jest wymagane.

</details>
