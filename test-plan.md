# Plan testów Travel Anywhere

## W skrócie

| Rodzaj | Folder | Narzędzia | Ile | Co musi działać | Token Sabre |
|---|---|---|---|---|---|
| Unit BE | `travel-anywhere-be/src/test/java` | JUnit 5 + AssertJ | 3 | nic | nie |
| Unit UI | `travel-anywhere-ui` (`*.test.ts(x)`) | Vitest + React Testing Library | 3 | nic | nie |
| API BE | `travel-anywhere-be-qa` | TestNG + REST Assured | 4 | BE | nie |
| Integracyjne UI | `travel-anywhere-ui-qa` | Playwright + `page.route` | 5 | UI | nie |
| E2E (systemowe) | `travel-anywhere-ui-qa` | Playwright | 3 | UI + BE + Sabre cert | **tak** |

Testy, które celowo nie przechodzą, mają jedną z dwóch grup: **`known-defect`** (potwierdzony błąd aplikacji) albo **`requirements-unclear`** (wymaganie niejasne, test sprawdza naszą interpretację). Zielony build wykluczający obie grupy:

```bash
mvn test -DexcludedGroups=known-defect,requirements-unclear                 # travel-anywhere-be, travel-anywhere-be-qa
java ... org.testng.TestNG -excludegroups known-defect,requirements-unclear ...   # travel-anywhere-ui-qa
```

## Środowisko

<details>
<summary><b>Testowałem na wersjach z tabeli poniżej. Inne wersje narzędzi mogą dawać inne wyniki.</b></summary>

„Źródło” mówi, skąd wzięła się wersja: **repo** to wersja ustalona w oryginalnym kodzie (`pom.xml`, `package.json`), **środowisko** to to, co było zainstalowane lokalnie, a **wybór** to decyzja podjęta w trakcie.

| Element | Wersja | Źródło |
|---|---|---|
| System | macOS (Darwin 25.6) | środowisko |
| JDK | OpenJDK 25.0.4 (JetBrains JBR), kompilacja z target 21 | JDK: środowisko; target 21: repo |
| Maven | 3.10.2 | środowisko |
| Spring Boot (BE) | 3.5.5 | repo |
| JUnit Jupiter / AssertJ / Mockito | 5.12.2 / 3.27.4 / 5.17.0 | repo (`spring-boot-starter-test`, wersje zarządzane przez Spring Boot) |
| TestNG / REST Assured / Jackson (BE-QA) | 7.10.2 / 5.5.6 / 2.17.0 | repo |
| Playwright Java / Chromium (UI-QA) | 1.54.0 / build 1181 | repo; Chromium pobiera `playwright install` zgodnie z wersją biblioteki |
| Node.js / npm | 22.16.0 / 10.9.2 (npm dołączony do Node) | **wybór**: wybraliśmy aktualne LTS dostępne lokalnie |
| Next.js / React / TypeScript | 15.5.27 / 19.1.9 / 5.9.2 | repo |
| Vitest / jsdom | ^4.1.12 / ^29.1.1 | **wybór**: Vitest 5 koliduje z istniejącym `@types/node@^20`, a jsdom 30+ wymaga Node>22.16 |
| React Testing Library (`react` / `dom` / `jest-dom` / `user-event`) | ^16.3.3 / ^10.4.2 / ^6.10.0 / ^14.6.14 | **wybór**: najnowsze wersje zgodne z React 19 i Vitest 4 |
| Sabre API | środowisko cert (`api-crt.cert.havail.sabre.com`) | repo (adresy na sztywno w UI) |

- Nowe zależności dobieramy tak, żeby **nie zmieniać żadnej istniejącej**.
- Lockfile generujemy npm-em z tabeli (10.9.2), a nie nowszym.

</details>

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
<summary><b>Test, który nie przechodzi, zostaje w zestawie i ma jedną z dwóch grup: <code>known-defect</code> albo <code>requirements-unclear</code>.</b></summary>

| Grupa | Kiedy | Co sprawdza test |
|---|---|---|
| `known-defect` | Potwierdziliśmy, że to błąd: aplikacja łamie wymaganie, specyfikację OpenAPI albo własną, jawnie zapisaną intencję w kodzie | Zachowanie **oczekiwane**, więc test pada, dopóki błąd nie zostanie naprawiony |
| `requirements-unclear` | Nie wiadomo, jak powinno być: wymaganie milczy albo da się je czytać na dwa sposoby | Zachowanie, które **uznajemy za właściwe** w naszej interpretacji, opisanej w komentarzu |

Dlaczego tak:
- Rozdzielamy dwie różne informacje. `known-defect` znaczy „do naprawy”, `requirements-unclear` znaczy „do ustalenia z właścicielem wymagań”. Jedna wspólna grupa `known-failure` je mieszała.
- Test `requirements-unclear` zastępuje dyskusję nad user story **powtarzalnym, automatycznym przypadkiem**. Pokazuje dokładnie, o które zachowanie pytamy, a po ustaleniu wystarczy zostawić test albo odwrócić asercję.
- Wyłączenie testu (`enabled = false`, `@Disabled`) albo odwrócenie wyniku (`expectedExceptions`) ukryłoby problem, więc tego nie robimy.

Oznaczenie:
- TestNG: komentarz `// KNOWN DEFECT: <powód>` albo `// REQUIREMENTS UNCLEAR: <pytanie i nasza interpretacja>`, a w `@Test` `groups = "..."` i `description` z tym samym prefiksem.
- JUnit 5 (unit BE): `@Tag("known-defect")` / `@Tag("requirements-unclear")` z takim samym komentarzem.
- Przy data providerze do osobnej metody przenosimy tylko przypadki, które padają. Gdy przypadki należą do różnych grup, każda grupa dostaje swoją metodę.

Uruchamianie:
- Pełny przebieg pokazuje wszystkie znane problemy: `mvn test`.
- Zielony przebieg: `mvn test -DexcludedGroups=known-defect,requirements-unclear`. Tak budujemy BE przed startem aplikacji (`mvn clean install -DexcludedGroups=...`), bo inaczej `install` przerwie się na testach z tych grup.

</details>

<details>
<summary><b>Testy przeglądarkowe domyślnie idą headless. Okno przeglądarki włącza <code>-Dheaded=true</code>.</b></summary>

- Jedna konwencja dla wszystkich klas uruchamiających przeglądarkę (`PlaywrightRunner`, `MockedPlaywrightRunner`): `.setHeadless(!Boolean.getBoolean("headed"))`.
- Headless nie zabiera fokusu i nie otwiera okien przy każdym przebiegu. Działa też na maszynie bez ekranu, np. w CI.
- Flaga `headed` jest domyślnie wyłączona (brak właściwości = `false`), więc nie trzeba jej podawać. Włącza się ją tylko do debugowania. Podobnie nazywa się opcja w Playwright CLI (`--headed`).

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
- Do sprawdzenia: nakładające się daty, rozłączne daty, inny email z tymi samymi datami i **wspólny dzień graniczny** (wyjazd = przyjazd).
- Wspólny dzień graniczny: `requirements-unclear` (rozbieżność 6). Test oczekuje konwencji hotelowej (dzień wyjazdu jest wolny dla kolejnego pobytu), a obecny kod zwraca 409, więc test pada.

</details>

<details>
<summary><b>2. <code>FutureOrCurrentDateValidator</code> i <code>FutureDateValidator</code>: granica „dziś”.</b></summary>

- Jeden test na oba walidatory, bo różnią się tylko traktowaniem dzisiejszej daty.
- Do sprawdzenia: wczoraj, dziś, jutro i niepoprawny format.
- Wartością jest tu precyzja granicy „dziś”, której przez API nie da się sprawdzić bez ryzyka.
- Do walidatorów wstrzykujemy `java.time.Clock`. Dziś wołają `LocalDate.now()` bez argumentów, więc test zależy od zegara systemowego i nie może sprawdzić granicy deterministycznie.
  - Walidatory to zwykłe klasy, a nie beany Springa: `BookingValidator.validateCreateBookingRequest(...)` jest statyczne i sam tworzy pozostałe walidatory przez `new`.
  - Każdy walidator dostaje drugi konstruktor z parametrem `Clock`. Konstruktor bezargumentowy zostaje i używa `Clock.systemDefaultZone()`. `BookingValidator` dostaje przeciążenie z parametrem `Clock`, a obecna sygnatura deleguje do niego z zegarem systemowym.
  - `BookingController` i zachowanie aplikacji się nie zmieniają.
  - W testach podajemy `Clock.fixed(...)`. Dzięki temu można sprawdzić przypadek „tuż przed północą” i testy nie zależą od dnia, w którym są uruchamiane.
- Dlaczego warto zmienić kod BE:
  - Unit testy BE i tak wymagają commita do repozytorium backendu (nowe `src/test/java`), więc jedna zmiana więcej w tym samym repo nic nie kosztuje organizacyjnie.
  - Zmiana nie wpływa na pracę developerów: kontrakt API, logika walidacji i sposób uruchamiania aplikacji zostają te same. Korzystają z niej tylko testerzy.
  - To ten sam rodzaj zmiany pod testowalność co eksport schematu Zod w UI (Unit UI 1).

</details>

<details>
<summary><b>3. <code>EndDateAfterStartDateValidator</code>: koniec po początku.</b></summary>

Do sprawdzenia: koniec po początku (OK), ta sama data, koniec przed początkiem i niepoprawny format.

</details>

### Unit UI (`travel-anywhere-ui`)

<details>
<summary><b>1. Schemat Zod formularza rezerwacji, wyeksportowany z <code>HotelReservationForm.tsx</code> i testowany jako czysta funkcja: granice liczby gości, wymagane pola, email.</b></summary>

- Do sprawdzenia: 1 i 10 gości (OK), 0 i 11 (błąd), brak wymaganych pól, niepoprawny email, a także treść komunikatów błędów zdefiniowanych w schemacie.
- Jedyna zmiana w kodzie UI to dodanie `export` przy schemacie. Zachowanie aplikacji się nie zmienia.
- Dlaczego eksportujemy: i tak modyfikujemy `travel-anywhere-ui` (zależności testowe, konfiguracja Vitest, skrypt `npm test`), więc udostępnienie schematu do testów jest naturalnym krokiem. Test czystej funkcji jest szybszy i nie zależy od Formika ani DOM, a błąd wskazuje wprost na regułę walidacji.
- To, co użytkownik faktycznie widzi w formularzu, sprawdza Integracyjne UI 4. Tam wychodzi rozbieżność 9: schemat ma poprawne komunikaty, a `zod-formik-adapter` je gubi.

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

- Happy path i podstawowy kontrakt HTTP.
- Odpowiedź `POST` jest niezgodna ze specyfikacją: OpenAPI (`booking-api.yml`) obiecuje JSON `{"id": ...}`, a BE zwraca tekst `Booking created successfully with ID: <uuid>`.
  - Test happy path wyciąga ID z tekstu i przechodzi, żeby dalsze scenariusze mogły z niego korzystać.
  - Osobny test oczekuje JSON-a ze specyfikacji i ma grupę `known-defect` (rozbieżność 8). Specyfikacja to kontrakt API, więc to potwierdzony błąd, a nie niejasność.

</details>

<details>
<summary><b>2. Brakujące pola, niepoprawny email albo niepoprawne daty dają 400, a rezerwacja nie jest zapisywana.</b></summary>

- Walidacja Bean Validation z wygenerowanego modelu działa tylko w działającym Springu, dlatego testujemy ją na tym poziomie.
- Pusty email (`""`) jest akceptowany: `known-defect` (rozbieżność 7), bo pole jest wymagane.
- `username@domain` jest akceptowany: `requirements-unclear`. Według RFC i Jakarta `@Email` to poprawny adres, a wymagania nie mówią, czy domena musi mieć kropkę.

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

- Mock `localhost:8080` zwraca 400 albo 409, a test sprawdza, że nie wyszło żadne żądanie przy niepoprawnym formularzu.
- Dwa dodatkowe testy z grupami:
  - Puste imię, nazwisko i email pokazują ogólne „Required” zamiast komunikatów zapisanych w schemacie (np. „First name is required”): `known-defect` (rozbieżność 9). Kod jawnie definiuje te komunikaty, a `zod-formik-adapter` zamienia `""` na `undefined`, więc nigdy się nie pokazują.
  - Przy 400 lub 409 z BE UI pokazuje tylko „Error during booking creation.” i gubi powód (np. komunikat o konflikcie dat): `requirements-unclear` (rozbieżność 10). Wymaganie `hotel-booking.md` nie mówi, jaki komunikat ma się pojawić. Test oczekuje, że użytkownik zobaczy powód z BE.

</details>

<details>
<summary><b>5. Widok Bookings: pusta lista pokazuje stan pusty, a błąd BE pokazuje komunikat.</b></summary>

W pierwotnym planie ten scenariusz był w E2E. Przenieśliśmy go tutaj, bo wymaga mocka albo wyłączenia BE, więc nie jest testem całego systemu.

</details>

### E2E (`travel-anywhere-ui-qa`, prawdziwy Sabre i BE)

<details>
<summary><b>1. Logowanie ATK udostępnia wyszukiwanie i link Bookings, a bez logowania Bookings nie pokazuje danych. Druga część to <code>known-defect</code>.</b></summary>

- `user-authentication.md` wprost mówi „Authentication is required for booking and viewing bookings”, a UI nie wymusza logowania na `/bookings` (rozbieżność 2). Wymaganie jest jednoznaczne, więc to `known-defect`.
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

## Zaobserwowane rozbieżności

<details>
<summary><b>10 rozbieżności między wymaganiami, specyfikacją a implementacją. 7 z nich ma test (kolumna „Test”). Rozwiń, żeby zobaczyć listę.</b></summary>

| # | Rozbieżność | Klasyfikacja | Test |
|---|---|---|---|
| 1 | `Location` nie renderuje pola Country, chociaż wymagają go wymagania projektu. | defekt | — |
| 2 | Logowanie ATK zapisuje token bez weryfikacji, a `/bookings` nie wymaga uwierzytelnienia, choć `user-authentication.md` tego wymaga. | `known-defect` | E2E 1 |
| 3 | Wymaganie Location Search mówi o przyciskach radiowych, a UI renderuje checkboxy (`Form.Check`). Trzeba ustalić, czy wybór wielu kategorii jest zamierzony. | niejasne wymaganie | — |
| 4 | Widok Bookings nie pokazuje statusu rezerwacji, chociaż wymaganie go wymienia. | defekt | — |
| 5 | BE trzyma rezerwacje tylko w pamięci (znikają po restarcie), a API nie uwierzytelnia dostępu. | defekt architektury, poza zakresem testów | — |
| 6 | Walidator konfliktów traktuje wspólny dzień graniczny (wyjazd = przyjazd) jako nakładanie się. Semantyka pobytów nie jest opisana. | `requirements-unclear` | Unit BE 1 |
| 7 | Pusty email (`""`) przechodzi walidację BE, chociaż pole jest wymagane. Do tego `username@domain` przechodzi, a nie wiadomo, czy powinien. | `known-defect` / `requirements-unclear` | API 2 |
| 8 | `POST /booking` zwraca tekst zamiast JSON-a `{"id": ...}` ze specyfikacji OpenAPI. | `known-defect` | API 1 |
| 9 | Puste imię, nazwisko i email pokazują „Required” zamiast komunikatów zdefiniowanych w schemacie formularza. | `known-defect` | Integracyjne UI 4 |
| 10 | Przy 400 lub 409 z BE formularz pokazuje ogólny komunikat i gubi powód odrzucenia. | `requirements-unclear` | Integracyjne UI 4 |

Rozbieżności 1, 3 i 4 nie mają testu. Można je dopisać jako kolejne przypadki.

</details>
