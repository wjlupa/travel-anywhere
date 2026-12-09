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
| Vitest / jsdom | ~4.0.18 (z vite 7.3.8) / ^29.1.1 | **wybór**: Vitest 5 koliduje z istniejącym `@types/node@^20`. Vitest 4.1+ wywraca npm 10.9.2 (`edgesOut`): przez peer dependency na vite 8 npm dociąga `@vitejs/devtools-vitest`, a ten Vitest 5. W 4.0.x vite jest zwykłą zależnością, więc instalacja przechodzi. jsdom 30+ wymaga Node>22.16 |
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
- Wszystkie mocki są w jednej klasie `components/mocks/ApiMocks.java`. Test mówi tylko, jaką odpowiedź chce dostać (`mocks.geoSearch(...)`, `mocks.bookingsError(500)`), a szczegóły formatu Sabre i BE są w jednym miejscu.
- Mock odpowiada stałą treścią i nie odtwarza logiki BE (walidacji, konfliktów, zapisu). Mock z własną walidacją sprawdzałby sam siebie, a nie BE, i rozjeżdżałby się z prawdziwym kodem. Reguły BE sprawdzają API 2–4.

</details>

<details>
<summary><b>Testy Playwright używają page objectów. Test nie zawiera selektorów CSS.</b></summary>

- Każda strona UI ma swoją klasę w `components/pages/`: `LoginPage`, `MainPage`, `BookingFormPage`, `BookingsPage`. Te same klasy wykorzystują testy E2E i integracyjne UI.
- Gdy zmieni się znacznik w UI, poprawiamy jeden page object, a nie każdy test.
- Page object zwraca `Locator`, a asercje (`assertThat`) zostają w teście. Dzięki temu z testu od razu widać, co jest sprawdzane.
- Wyjątek: `BasicTests` (E2E 3, Wojtek) zostaje w pierwotnym stylu, z lokatorami w teście. Nie przepisujemy go, żeby nie zmieniać cudzego scenariusza.

</details>

<details>
<summary><b>Test, który nie przechodzi, zostaje w zestawie i ma jedną z dwóch grup: <code>known-defect</code> albo <code>requirements-unclear</code>.</b></summary>

| Grupa | Kiedy | Co sprawdza test |
|---|---|---|
| `known-defect` | Potwierdziliśmy, że to błąd: aplikacja łamie wymaganie, specyfikację OpenAPI albo własną, jawnie zapisaną intencję w kodzie | Zachowanie **oczekiwane**, więc test pada, dopóki błąd nie zostanie naprawiony |
| `requirements-unclear` | Nie wiadomo, jak powinno być: wymaganie milczy, da się je czytać na dwa sposoby albo różne źródła (wymagania UI i BE, wymaganie i specyfikacja OpenAPI) mówią co innego | Zachowanie, które **uznajemy za właściwe** w naszej interpretacji, opisanej w komentarzu |

Dlaczego tak:
- Rozdzielamy dwie różne informacje. `known-defect` znaczy „do naprawy”, `requirements-unclear` znaczy „do ustalenia z właścicielem wymagań”. Jedna wspólna grupa `known-failure` je mieszała.
- Test `requirements-unclear` zastępuje dyskusję nad user story **powtarzalnym, automatycznym przypadkiem**. Pokazuje dokładnie, o które zachowanie pytamy, a po ustaleniu wystarczy zostawić test albo odwrócić asercję.
- **Rozbieżności między źródłami wymagań zgłaszamy.** Gdy wymagania UI i BE (albo wymaganie i specyfikacja) opisują to samo pole lub regułę inaczej, np. data urodzenia w przyszłości, długość nazwiska 40 vs 32 albo minimalna długość imienia 1 vs 2, nie wybieramy po cichu jednej wersji. Test dostaje `requirements-unclear`, a pozycja w `errors.txt` linię „Do zgłoszenia PO” z pytaniem do product ownera, która wersja jest poprawna. Takie rozbieżności powinny być docelowo rozstrzygnięte w samych wymaganiach.
- Wyłączenie testu (`enabled = false`, `@Disabled`) albo odwrócenie wyniku (`expectedExceptions`) ukryłoby problem, więc tego nie robimy.

Oznaczenie:
- TestNG: komentarz `// KNOWN DEFECT: <powód>` albo `// REQUIREMENTS UNCLEAR: <pytanie i nasza interpretacja>`, a w `@Test` `groups = "..."` i `description` z tym samym prefiksem.
- JUnit 5 (unit BE): `@Tag("known-defect")` / `@Tag("requirements-unclear")` z takim samym komentarzem.
- Vitest (unit UI): nazwa testu zaczyna się od `[known-defect]` albo `[requirements-unclear]`, nad testem jest taki sam komentarz. Vitest nie ma grup jak TestNG, a `test.fails` odwraca wynik, więc go nie używamy. Zielony przebieg: `npx vitest run -t '^(?!.*\[(known-defect|requirements-unclear)\])'` (`.*`, bo pełna nazwa testu zaczyna się od nazwy bloku `describe`).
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

<details>
<summary><b>Wymaganie: testy nie mogą pokrywać wyłącznie ścieżek pozytywnych, a szczególną uwagę zwracamy na przypadki brzegowe. Każdy scenariusz poniżej ma wprost wypisane przypadki negatywne i brzegowe.</b></summary>

- **Przypadek negatywny** to niepoprawne dane wejściowe albo błąd zależności (BE, Sabre), na który aplikacja ma zareagować odrzuceniem albo komunikatem.
- **Przypadek brzegowy** to wartość na granicy reguły i tuż za nią: obie strony granicy testujemy zawsze w parze, np. 1 i 0 gości, 10 i 11 gości, dziś i wczoraj, wspólny dzień wyjazdu i przyjazdu.
- Granice bierzemy z trzech źródeł: wymagań (`travel-anywhere-requirements/`), specyfikacji OpenAPI (`booking-api.yml`) i schematu formularza UI. Gdy źródła podają różne granice (np. długość nazwiska: 40 w UI, 32 w BE), każdą testujemy tam, gdzie jest zaimplementowana: granice UI w Unit UI 1, granice BE w API 2.
- Jeden przypadek na ścieżkę w kodzie. Gdy dwa wejścia przechodzą przez ten sam kod (np. Sabre 500 i 401 trafiają do jednego `catch` z jednym komunikatem), testujemy jedno z nich. To projekt szkoleniowy, więc wolimy mniej testów, które łatwo przeczytać i utrzymać, niż pełną kombinatorykę. Przy każdym scenariuszu niżej punkt „Czego nie testujemy” mówi, co pominęliśmy i dlaczego.
- Testy E2E są celowo pozytywne: sprawdzają główne ścieżki użytkownika na prawdziwym systemie. Przypadki negatywne i brzegowe dla tych samych funkcji są niżej w piramidzie (unit, API, integracyjne UI), gdzie są tanie i deterministyczne. Wyjątkiem jest E2E 1, które ma ścieżkę negatywną (brak logowania, niepoprawny token).

</details>

## Przypadki testowe

### Unit BE (`travel-anywhere-be`)

<details>
<summary><b>1. <code>BookingValidator</code>: konflikt rezerwacji dla tego samego emaila daje 409, rezerwacje rozłączne przechodzą.</b></summary>

- To najważniejsza logika biznesowa w BE, a do tej pory była sprawdzana tylko przez API.
- Pozytywne: rozłączne daty, inny email z tymi samymi datami, pusta lista istniejących rezerwacji.
- Negatywne: nakładające się daty, nowa rezerwacja w całości wewnątrz istniejącej, nowa rezerwacja obejmująca istniejącą, identyczny zakres dat.
- Brzegowe:
  - **Wspólny dzień graniczny** (wyjazd = przyjazd) w obu kolejnościach: `requirements-unclear` (`errors.txt`: „Walidator konfliktów traktuje wspólny dzień graniczny…”). Test oczekuje konwencji hotelowej (dzień wyjazdu jest wolny dla kolejnego pobytu), a obecny kod zwraca 409, więc test pada.
  - Rezerwacje oddzielone dokładnie jednym wolnym dniem: brak konfliktu.
  - Ten sam email różniący się wielkością liter: test sprawdza obecne zachowanie, bo wymagania tego nie określają.

</details>

<details>
<summary><b>2. <code>FutureOrCurrentDateValidator</code> i <code>FutureDateValidator</code>: granica „dziś”.</b></summary>

- Jeden test na oba walidatory, bo różnią się tylko traktowaniem dzisiejszej daty.
- Pozytywne: data daleko w przyszłości.
- Negatywne: data daleko w przeszłości, niepoprawny format (`dd-MM-yyyy`, tekst, pusty string), nieistniejąca data (`2026-02-30`, `2026-13-01`).
- Brzegowe: wczoraj, dziś i jutro dla obu walidatorów, 29 lutego w roku przestępnym i nieprzestępnym, oraz „tuż przed północą” i „tuż po północy” przy zegarze ustawionym przez `Clock.fixed(...)`.
- Wartością jest tu precyzja granicy „dziś”, której przez API nie da się sprawdzić bez ryzyka.
- Do walidatorów wstrzykujemy `java.time.Clock`. Dziś wołają `LocalDate.now()` bez argumentów, więc test zależy od zegara systemowego i nie może sprawdzić granicy deterministycznie.
  - Walidatory to zwykłe klasy, a nie beany Springa: `BookingValidator.validateCreateBookingRequest(...)` jest statyczne i sam tworzy pozostałe walidatory przez `new`.
  - Walidatory zależne od dzisiejszej daty (`FutureDateValidator`, `FutureOrCurrentDateValidator`) dostają drugi konstruktor z parametrem `Clock`. `EndDateAfterStartDateValidator` porównuje tylko dwie podane daty, więc nie dostaje zegara, bo byłby nieużywany. Konstruktor bezargumentowy zostaje i używa `Clock.systemDefaultZone()`. `BookingValidator` dostaje przeciążenie z parametrem `Clock`, a obecna sygnatura deleguje do niego z zegarem systemowym.
  - `BookingController` i zachowanie aplikacji się nie zmieniają.
  - W testach podajemy `Clock.fixed(...)`. Dzięki temu można sprawdzić przypadek „tuż przed północą” i testy nie zależą od dnia, w którym są uruchamiane.
- Dlaczego warto zmienić kod BE:
  - Unit testy BE i tak wymagają commita do repozytorium backendu (nowe `src/test/java`), więc jedna zmiana więcej w tym samym repo nic nie kosztuje organizacyjnie.
  - Zmiana nie wpływa na pracę developerów: kontrakt API, logika walidacji i sposób uruchamiania aplikacji zostają te same. Korzystają z niej tylko testerzy.
  - To ten sam rodzaj zmiany pod testowalność co eksport schematu Zod w UI (Unit UI 1).

</details>

<details>
<summary><b>3. <code>EndDateAfterStartDateValidator</code>: koniec po początku.</b></summary>

- Pozytywne: koniec kilka dni po początku, zakres przechodzący przez koniec roku.
- Negatywne: koniec przed początkiem, niepoprawny format którejkolwiek daty.
- Brzegowe: koniec równy początkowi (odrzucony) i koniec dokładnie dzień po początku (przyjęty).
- Brak (`null`) daty: walidator celowo zwraca `true`, bo brakujące pole odrzuca `@NotNull` z wygenerowanego modelu (komentarz w kodzie). Unit test sprawdza to przekazanie odpowiedzialności, a faktyczne odrzucenie braku daty (400) sprawdza API 2.

</details>

### Unit UI (`travel-anywhere-ui`)

<details>
<summary><b>1. Schemat Zod formularza rezerwacji, wyeksportowany z <code>HotelReservationForm.tsx</code> i testowany jako czysta funkcja: granice liczby gości, wymagane pola, email.</b></summary>

- Pozytywne: kompletne, poprawne dane.
- Negatywne: puste imię i nazwisko, niepoprawny email (`username@`), data urodzenia w przyszłości, data startu w przeszłości, koniec przed początkiem. Przy każdym błędzie sprawdzamy też treść komunikatu zdefiniowanego w schemacie.
- Brzegowe:
  - liczba gości 1 i 10 (OK) oraz 0 i 11 (błąd);
  - imię o długości 1 i 40 znaków (OK) oraz 0 i 41 (błąd);
  - data startu dziś (wymaganie: „cannot be in the past”, więc ma przejść; UI ją odrzuca, więc ten przypadek to `known-defect`) i wczoraj;
  - data urodzenia wczoraj (OK), dziś (wymaganie: „must be in the past”, więc błąd; schemat ją przyjmuje, więc to `known-defect`) i jutro (błąd);
  - Testy z datą „dziś” zależą od strefy czasowej. Schemat porównuje `new Date("YYYY-MM-DD")`, czyli północ UTC, z bieżącą chwilą. W Polsce między 00:00 a 01:00 (latem do 02:00) „dziś” w UTC to jeszcze wczoraj, więc oba testy `known-defect` z dzisiejszą datą (start i urodzenie) mogą wtedy przejść. Przypadki ±1 dzień są od tego niezależne.
  - koniec równy początkowi (błąd; schemat go przyjmuje, więc to `known-defect`) i dzień po początku (OK).
- Jedyna zmiana w kodzie UI to dodanie `export` przy schemacie. Zachowanie aplikacji się nie zmienia.
- Dlaczego eksportujemy: i tak modyfikujemy `travel-anywhere-ui` (zależności testowe, konfiguracja Vitest, skrypt `npm test`), więc udostępnienie schematu do testów jest naturalnym krokiem. Test czystej funkcji jest szybszy i nie zależy od Formika ani DOM, a błąd wskazuje wprost na regułę walidacji.
- Czego nie testujemy:
  - Braku każdego pola osobno (pole nieobecne w obiekcie). Komunikat „Required” pochodzi wtedy z Zoda, a nie z naszego schematu, więc test sprawdzałby bibliotekę.
  - Wielu wariantów niepoprawnego emaila. Wszystkie sprawdza ta sama reguła `z.string().email()`, więc jeden przypadek wystarczy.
  - Granic długości nazwiska. Nazwisko ma w schemacie tę samą regułę co imię (`min(1)`, `max(40)`), więc test byłby kopią.
- To, co użytkownik faktycznie widzi w formularzu, sprawdza Integracyjne UI 4. Tam wychodzi defekt z `errors.txt` „Puste pola formularza pokazują "Required"…”: schemat ma poprawne komunikaty, ale formularz ich nie pokazuje.

</details>

<details>
<summary><b>2. <code>Location</code>: renderuje tylko dostępne pola, a przycisk Order pokazuje wyłącznie dla hotelu.</b></summary>

- Komponent prezentacyjny bez sieci i mapy, więc idealny do React Testing Library.
- Pozytywne: hotel pokazuje nazwę, odległość, adres i kraj (kraj to `known-defect`, bo UI go nie wyświetla), przycisk Order prowadzi do `/form/{Id}`, a kliknięcie karty zaznacza lokalizację.
- Negatywne: kategorie AIR, RAIL i CAR nie mają przycisku Order.
- Brzegowe: lokalizacja bez pól opcjonalnych (tylko nazwa) nie pokazuje pustych etykiet (wymaganie: „If field is missing it should not be displayed”). Odległość 0 to wartość, a nie brak pola, więc musi się wyświetlić (`known-defect`, bo UI ją ukrywa).
- Czego nie testujemy: każdego brakującego pola osobno. Każde pole ma w `Location.tsx` własny, niezależny warunek, a jeden test ze wszystkimi polami brakującymi przechodzi przez wszystkie te warunki naraz.

</details>

<details>
<summary><b>3. <code>LoginPanel</code>: przełącznik „use ATK” zmienia zestaw pól.</b></summary>

- Testujemy tylko przełączanie pól.
- Pozytywne: domyślnie jest tylko pole ATK, bez pól login i hasło.
- Negatywne: po wyłączeniu przełącznika pole ATK znika (`queryByLabelText` zwraca `null`, czyli pola nie ma w DOM), a pojawiają się login i hasło (typ `password`).
- Czego nie testujemy:
  - Podwójnego przełączenia. Przełącznik to jedna zmienna stanu w React, więc powrót do stanu początkowego nie ma osobnej logiki.
  - Atrybutów `name` pól. To szczegół implementacji, a użytkownik widzi pola po etykietach.
  - Logowania z nawigacją i zapisem cookie. Wymagałoby mockowania `next/navigation` i `react-cookie`, czyli dużo setupu jak na unit test. To pokrywa E2E 1.

</details>

### API BE (`travel-anywhere-be-qa`)

<details>
<summary><b>1. Poprawny <code>POST /booking</code> zwraca sukces z identyfikatorem, a <code>GET /booking</code> zawiera nową rezerwację.</b></summary>

- Happy path i podstawowy kontrakt HTTP. To jedyny scenariusz API, który jest celowo pozytywny. Ścieżki negatywne i brzegowe dla `POST` są w API 2–4.
- Brzegowe: `GET /booking` na świeżym BE zwraca pustą listę `[]`, a nie błąd.
- Odpowiedź `POST` jest niezgodna ze specyfikacją: OpenAPI (`booking-api.yml`) obiecuje JSON `{"id": ...}`, a BE zwraca tekst `Booking created successfully with ID: <uuid>`.
  - Test happy path wyciąga ID z tekstu i przechodzi, żeby dalsze scenariusze mogły z niego korzystać.
  - Osobny test oczekuje JSON-a ze specyfikacji i ma grupę `known-defect` (`errors.txt`: „POST /booking zwraca tekst zamiast JSON-a…”). Specyfikacja to kontrakt API, więc to potwierdzony błąd, a nie niejasność.

</details>

<details>
<summary><b>2. Brakujące pola, niepoprawny email albo niepoprawne daty dają 400, a rezerwacja nie jest zapisywana.</b></summary>

- Walidacja Bean Validation z wygenerowanego modelu działa tylko w działającym Springu, dlatego testujemy ją na tym poziomie.
- Negatywne: brak każdego wymaganego pola osobno (`null`), pusty `hotelId`, niepoprawny email, data startu w przeszłości, koniec przed początkiem, data urodzenia w przyszłości, niepoprawny format daty, ciało, które nie jest JSON-em.
- Brzegowe (każda granica z obu stron):
  - `hotelName`, `firstName`, `lastName`: 1 znak (400) i 2 znaki (OK);
  - `lastName`: 32 znaki (OK) i 41 znaków (400). 33 i 40 znaków to `requirements-unclear`: spec BE ma `maxLength: 32`, a UI i wymaganie pozwalają na 40, więc test oczekuje 200 według wymagania i do czasu decyzji PO pada;
  - data startu dziś (OK) i wczoraj (400);
  - koniec równy początkowi (400) i dzień po początku (OK).
- Po każdym 400 sprawdzamy, że rezerwacja nie została zapisana.
- Pusty email (`""`) jest akceptowany: `known-defect` (`errors.txt`: „Walidacja emaila w BE”), bo pole jest wymagane.
- `username@domain` jest akceptowany: `requirements-unclear`. Według RFC i Jakarta `@Email` to poprawny adres, a wymagania nie mówią, czy domena musi mieć kropkę.

</details>

<details>
<summary><b>3. Liczba gości: 1 i 10 dają sukces, 0 i 11 dają 400.</b></summary>

- Wartości graniczne zakresu 1–10 ze specyfikacji OpenAPI i wymagania `hotel-booking.md`.
- Brzegowe: 1 i 10 (OK) oraz 0 i 11 (400).
- Negatywne: liczba ujemna (-1), brak pola, wartość niecałkowita (`2.5`) i tekst (`"two"`).

</details>

<details>
<summary><b>4. Nakładająca się rezerwacja dla tego samego emaila daje 409, a <code>GET ?name=</code> filtruje wyniki (brak dopasowań daje pustą listę).</b></summary>

- Test unit sprawdza logikę konfliktu, a ten test sprawdza, że trafia ona do odpowiedzi HTTP jako 409 z komunikatem.
- Negatywne: nakładająca się rezerwacja daje 409 i nie jest zapisywana.
- Brzegowe: wspólny dzień graniczny przez HTTP (ta sama klasyfikacja co w Unit BE 1), filtr `?name=` z pustą wartością, filtr dopasowujący część imienia, filtr bez dopasowań (pusta lista, a nie 404).
- Test wymaga unikalnych danych, bo stan BE jest współdzielony.

</details>

### Integracyjne UI (`travel-anywhere-ui-qa`, mocki HTTP)

<details>
<summary><b>1. Kliknięcie mapy wysyła do Sabre klikniętą pozycję i pokazuje wyniki z markerem.</b></summary>

- Mock pozwala sprawdzić treść żądania, czego test na prawdziwym Sabre nie zweryfikuje.
- Pozytywne: kliknięcie środka mapy wysyła po jednym żądaniu na każdą kategorię (HOTEL, AIR, RAIL, CAR) ze współrzędnymi środka mapy, a lista i mapa pokazują wszystkie wyniki z markerami.
- Negatywne: patrz Integracyjne UI 3 (pusta odpowiedź i błąd Sabre).
- Czego nie testujemy:
  - Kliknięcia poza środkiem mapy. Żeby sprawdzić współrzędne, test musiałby przeliczać piksele na stopnie tak jak Leaflet (rzut Web Mercator). To więcej matematyki niż samego testu, a UI i tak bierze współrzędne z eventu kliknięcia Leaflet.
  - Drugiego kliknięcia zastępującego wyniki. Wymagałoby mocka, który na kolejne wyszukiwania odpowiada inaczej. UI zastępuje listę wyników jednym `setMarkers`, więc ryzyko jest małe.

</details>

<details>
<summary><b>2. Zmiana kategorii aktualizuje listę i markery. Hotel ma przycisk Order, pozostałe kategorie go nie mają.</b></summary>

- Stała odpowiedź z mocka daje powtarzalną liczbę wyników w każdej kategorii.
- Pozytywne (data provider, po jednym przebiegu na kategorię): po zostawieniu jednej kategorii lista pokazuje tylko jej nazwy, a mapa tylko jej markery.
- Negatywne: AIR, RAIL i CAR nie mają przycisku Order.
- Czego nie testujemy:
  - Odznaczenia wszystkich kategorii ani odznaczenia i ponownego zaznaczenia. Przechodzą przez ten sam filtr listy kategorii, który sprawdza już test z jedną kategorią.
  - Kategorii bez wyników w odpowiedzi. Pustą odpowiedź sprawdza Integracyjne UI 3.

</details>

<details>
<summary><b>3. Pusta odpowiedź Sabre pokazuje „No results found…”, a błąd Sabre pokazuje komunikat błędu.</b></summary>

- Scenariusz w całości negatywny. Tych stanów nie da się wywołać na prawdziwym Sabre na żądanie.
- Negatywne: Sabre zwraca 500. Wymaganie `location-search.md` podaje dokładny komunikat: „Failed to fetch locations. You may not be logged in.”
- Brzegowe: pusta lista wyników (`GeoSearchResult: []`) pokazuje „No results found…”, a nie błąd. Ten sam komunikat jest widoczny przed wyszukiwaniem, więc test najpierw czeka na wszystkie cztery żądania.
- Czego nie testujemy: Sabre 401 (wygasły token) osobno. UI łapie każdy błąd w jednym `catch` i pokazuje ten sam komunikat, więc drugi status przechodzi przez ten sam kod.

</details>

<details>
<summary><b>4. Niepoprawny formularz nie wysyła POST, a błąd BE pokazuje komunikat i nie kasuje wpisanych danych.</b></summary>

- Mock `localhost:8080` zapisuje wysłane żądania, więc test widzi, czy POST w ogóle wyszedł i co zawierał.
- Pozytywne: poprawny formularz wysyła POST, a po 200 UI przechodzi na `/bookings`. W treści żądania sprawdzamy pola dodane przez stronę (`hotelId` z adresu, nazwa hotelu), email, format daty (`YYYY-MM-DD`) i liczbę gości jako liczbę. Tego nie sprawdzi E2E 3, bo widzi tylko wynik na liście, a nie treść żądania.
  - Nie sprawdzamy każdego pola osobno. Pola formularza trafiają do żądania jednym spreadem `...formData`, więc ryzykiem jest ich format, a nie to, czy w ogóle zostały przekazane.
- Negatywne:
  - niepoprawny formularz (zły email, 0 gości) pokazuje komunikaty pod polami i nie wysyła POST. Komunikaty pojawiają się już przy wpisywaniu, a brak żądania nie daje żadnego zdarzenia, na które można poczekać, więc test po kliknięciu Submit czeka chwilę, zanim sprawdzi, że POST nie wyszedł;
  - BE zwraca 409: UI pokazuje komunikat błędu, wpisane dane zostają w polach, a adres strony się nie zmienia.
- Dwa dodatkowe testy z grupami:
  - Puste imię, nazwisko i email pokazują ogólne „Required” zamiast komunikatów zapisanych w schemacie (np. „First name is required”): `known-defect` (`errors.txt`: „Puste pola formularza pokazują "Required"…”).
  - Przy 400 lub 409 z BE UI pokazuje tylko „Error during booking creation.” i gubi powód (np. komunikat o konflikcie dat): `requirements-unclear` (`errors.txt`: „Przy 400 albo 409 z BE formularz pokazuje ogólny komunikat…”). Wymaganie `hotel-booking.md` nie mówi, jaki komunikat ma się pojawić. Test oczekuje, że użytkownik zobaczy powód z BE.
- Czego nie testujemy:
  - BE 400 obok 409. UI obsługuje oba statusy w tym samym `catch`, więc wystarczy jeden.
  - Granic, w których UI i BE się różnią (nazwisko 33–40 znaków, imię lub nazwisko z 1 znakiem). Test musiałby mieć mock z walidacją BE, a wtedy sprawdzałby mock, a nie BE. Granice UI sprawdza Unit UI 1, granice BE API 2, a samą rozbieżność opisuje `errors.txt` z pytaniem do PO.
  - Dzisiejszej daty startu. To ta sama reguła schematu, którą jako `known-defect` sprawdza już Unit UI 1.

</details>

<details>
<summary><b>5. Widok Bookings: pusta lista pokazuje stan pusty, a błąd BE pokazuje komunikat.</b></summary>

- W pierwotnym planie ten scenariusz był w E2E. Przenieśliśmy go tutaj, bo wymaga mocka albo wyłączenia BE, więc nie jest testem całego systemu.
- Pozytywne: lista dwóch rezerwacji pokazuje nazwy obu hoteli.
- Negatywne: BE zwraca 500. Wymaganie `view-bookings.md` podaje komunikat „Error! Can't get Bookings!”.
- Brzegowe: pusta lista `[]` pokazuje stan pusty, a nie błąd.
- Format wiersza dat („From: … to: …, for N guests”) to osobny test `known-defect` (`errors.txt`: „Widok Bookings: wiersz dat bez dwukropków…”).
- Czego nie testujemy:
  - BE, który nie odpowiada. UI obsługuje brak odpowiedzi i 500 w tym samym `catch`, z tym samym komunikatem.
  - Osobno jednej i wielu rezerwacji. Lista to jedno `map` po tablicy, więc dwie rezerwacje sprawdzają oba przypadki.
  - Każdego pola w każdym wierszu. Format wiersza sprawdza test `known-defect`, a nazwa hotelu wystarczy, żeby odróżnić rezerwacje.

</details>

### E2E (`travel-anywhere-ui-qa`, prawdziwy Sabre i BE)

<details>
<summary><b>1. Logowanie ATK udostępnia wyszukiwanie i link Bookings, a bez logowania Bookings nie pokazuje danych. Druga część to <code>known-defect</code>.</b></summary>

- `user-authentication.md` wprost mówi „Authentication is required for booking and viewing bookings”, a UI nie wymusza logowania na `/bookings` (`errors.txt`: „Logowanie ATK nie weryfikuje tokenu…”). Wymaganie jest jednoznaczne, więc to `known-defect`.
- Ten scenariusz pokrywa też logowanie, które pominęliśmy w unit teście `LoginPanel`.
- Pozytywne: poprawny token odblokowuje wyszukiwanie.
- Negatywne: brak logowania (`/bookings` nie może pokazać danych: `known-defect`), niepoprawny token „abc” (wymaganie: „Failed login attempts show an error alert”; UI nie pokazuje alertu, więc to też `known-defect`, ta sama pozycja w `errors.txt`).

</details>

<details>
<summary><b>2. Wyszukanie, filtr na hotele i przejście przyciskiem Order do formularza wybranego hotelu.</b></summary>

- Główna ścieżka użytkownika. Część pokrywa już `FilterTests`, więc go rozbudowujemy: filtr każdej kategorii to jeden test z data providerem, a osobny test klika Order przy pierwszym hotelu i sprawdza nazwę hotelu w formularzu.
- Celowo pozytywny. Przypadki negatywne i brzegowe dla wyszukiwania i filtrów są w Integracyjnych UI 1–3.
- Filtr sprawdzamy jako „nie ma karty z inną kategorią”, a nie pętlą po kartach: pętla po pustej liście nie wykonałaby żadnej asercji i test przeszedłby zawsze. Sabre cert może nie zwrócić wyników jakiejś kategorii, więc niepustej listy wymagamy tylko dla hoteli.
- Czego nie testujemy: wyboru konkretnego (np. drugiego) hotelu ani adresu linku Order. Wyniki z Sabre cert zmieniają się w czasie, a powiązanie Order z `/form/{Id}` sprawdza Unit UI 2.

</details>

<details>
<summary><b>3. Wypełnienie i wysłanie rezerwacji, która potem pojawia się na stronie Bookings.</b></summary>

- Jedyny test, który sprawdza prawdziwy kontrakt UI–BE.
- Rozbudowujemy istniejący `BasicTests.shouldCreateBooking`. Lokator powinien szukać konkretnej rezerwacji (unikalny email), a nie pierwszego `.hotelName`, wtedy test przestanie zależeć od restartu BE.
- Celowo pozytywny. Przypadki negatywne i brzegowe formularza i API są w Unit UI 1, API 2–4 i Integracyjnym UI 4.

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

## Znane defekty i rozbieżności

<details>
<summary><b>Wszystkie znane defekty i rozbieżności, razem z krokami reprodukcji, są w <code>errors.txt</code>. Plan odwołuje się do pozycji po tytule.</b></summary>

- Plan opisuje, **jak** testujemy. `errors.txt` opisuje, **co** jest zepsute albo niejasne i jak to odtworzyć ręcznie. Dzięki temu listę defektów można przekazać developerom albo właścicielowi wymagań bez całego planu.
- Każda pozycja w `errors.txt` ma klasyfikację (`known-defect`, `requirements-unclear` albo pozycja bez testu), źródło oczekiwania (wymaganie albo specyfikacja), zachowanie oczekiwane i faktyczne, kroki reprodukcji, powiązany test i miejsce w kodzie.
- Każdy może w dowolnym momencie dopisać swoją obserwację na końcu `errors.txt`, w tym samym formacie. Nie musi to być wynik testu: wystarczy coś zauważonego w kodzie albo przy ręcznym klikaniu, a niepotwierdzone pozycje mają oznaczenie NIEPOTWIERDZONE.
- Pozycji nie numerujemy. Numeracja wymaga utrzymania (przy usunięciu albo wstawieniu pozycji) i powoduje konflikty, gdy dwie osoby dopiszą coś równolegle na różnych branchach. Pozycję identyfikuje tytuł.
- Nowy defekt znaleziony przez test najpierw dopisujemy do `errors.txt`, a dopiero potem oznaczamy test grupą.
- `.gitattributes` ustawia dla `errors.txt` strategię `merge=union`. Gdy dwie osoby dopiszą pozycje na końcu pliku na różnych branchach, git połączy obie części bez konfliktu. To kolejny powód, dla którego pozycje nie mają numerów. Po takim merge'u warto przejrzeć koniec pliku, bo union nie wykrywa duplikatów.

</details>
