# Strategia testowania Travel Anywhere

Plan opisuje docelowy zestaw i luki do uzupełnienia. Istniejące testy API i UI zostały zrefaktoryzowane; nie dodano nowych scenariuszy z poniższej listy. Niektóre punkty mogą już mieć częściowe pokrycie przez obecne testy.

## Zakres i miejsca uruchamiania

| Rodzaj | Co obejmuje | Repozytorium i narzędzia |
|---|---|---|
| Jednostkowe (6) | Pojedyncze walidatory BE oraz reguły i komponenty UI bez uruchamiania serwera | `travel-anywhere-be`: JUnit 5; `travel-anywhere-ui`: Vitest/React Testing Library |
| Integracyjne BE (4) | Kontrakt HTTP, walidację żądań, zapis/listowanie rezerwacji i filtrowanie | `travel-anywhere-be-qa`: TestNG + REST Assured, uruchomiony lokalny Spring BE |
| Integracyjne UI (4) | UI z kontrolowanymi odpowiedziami Sabre API i endpointu BE; filtrowanie, stany błędów i formularz | `travel-anywhere-ui-qa`: Playwright, `page.route`/mock odpowiedzi |
| Systemowe (4) | Główne przepływy w aplikacji z uruchomionym UI i BE; Sabre API stubowane, żeby wyniki były powtarzalne | `travel-anywhere-ui-qa`: Playwright E2E |

Unit testy nie powinny wymagać sieci ani uruchomionych aplikacji. Testy integracyjne BE powinny czyścić stan między scenariuszami lub używać unikalnych danych. Integracyjne UI powinny stubować zależności HTTP. Testy systemowe mają sprawdzać przepływ przez przeglądarkę oraz prawdziwy kontrakt UI–BE; wywołania zewnętrznego Sabre należy stubować.

## Przypadki do implementacji

### Jednostkowe — BE (`travel-anywhere-be`)

1. `FutureOrCurrentDateValidator`: akceptuje dzisiaj i przyszłość, odrzuca wczoraj oraz niepoprawny format.
2. `FutureDateValidator`: akceptuje jutro, odrzuca dzisiaj, przeszłość i niepoprawny format.
3. `EndDateAfterStartDateValidator`: akceptuje koniec po początku, odrzuca równą/cofniętą datę i niepoprawny format.

### Jednostkowe — UI (`travel-anywhere-ui`)

1. Schemat formularza rezerwacji: poprawne wartości graniczne (1 i 10 osób), wymagane pola, błędny email oraz ponad 10 osób.
2. `Location`: renderuje tylko dostępne pola, przycisk Order wyłącznie dla hotelu i brak przycisku dla innych kategorii.
3. `LoginPanel`: przełączenie use ATK zmienia zestaw pól; niepoprawne logowanie pokazuje alert, a poprawne ustawia token i nawiguje.

### Integracyjne — BE (`travel-anywhere-be-qa`)

1. POST `/booking` z poprawnym payloadem zwraca sukces z identyfikatorem, a GET `/booking` zawiera utworzoną rezerwację.
2. POST z brakującymi wymaganymi polami, niepoprawnym email lub datami zwraca 400 i nie zapisuje rezerwacji.
3. POST z liczbą gości poza zakresem 1–10 zwraca 400; scenariusz graniczny dla 1 i 10 gości kończy się powodzeniem.
4. Ponowna rezerwacja nachodząca datami dla tego samego emaila zwraca 409, a GET `?name=` filtruje po imieniu/nazwisku i dla braku dopasowań zwraca pustą listę.

### Integracyjne — UI (`travel-anywhere-ui-qa`)

1. Kliknięcie mapy wysyła żądanie z klikniętymi współrzędnymi i pokazuje wyniki oraz marker punktu wyszukiwania.
2. Zmiana kategorii aktualizuje listę i markery; hotel ma przycisk Order, pozostałe kategorie go nie mają.
3. Pusta odpowiedź pokazuje komunikat „No results found…”, a błąd pobierania lokalizacji — komunikat błędu wymagany w historyjce.
4. Niepoprawny formularz nie wysyła POST; błąd BE po poprawnym wypełnieniu pokazuje komunikat błędu bez utraty danych.

### Systemowe — E2E (`travel-anywhere-ui-qa`)

1. ATK login udostępnia wyszukiwanie i link Bookings; bez uwierzytelnienia strona rezerwacji nie ujawnia danych chronionych.
2. Użytkownik wyszukuje lokalizacje, filtruje hotele i przechodzi przyciskiem Order do formularza wybranego hotelu.
3. Użytkownik wypełnia poprawną rezerwację, wysyła ją przez UI do BE, a utworzony wpis pojawia się na stronie Bookings (podstawowe pokrycie ma już zrefaktoryzowany `BasicTests.shouldCreateBooking`; należy uwzględnić go przy planowaniu docelowej liczby testów).
4. Widok Bookings pokazuje stan pusty dla pustej listy oraz komunikat błędu, gdy BE nie odpowiada.

## Podział pracy

Docelowy podział obejmuje po 9 scenariuszy na osobę. Scenariusz systemowy utworzenia rezerwacji (A) ma już podstawowe pokrycie w zrefaktoryzowanym teście, więc do wykonania pozostaje 8 nowych scenariuszy po stronie A i 9 po stronie B. Osoba A skupia testy BE, osoba B testy UI; każda dostaje też po dwa scenariusze systemowe.

| Osoba A — 9 | Osoba B — 9 |
|---|---|
| 3 testy jednostkowe walidatorów BE | 3 testy jednostkowe UI |
| 4 integracyjne testy API BE | 4 integracyjne testy UI z mockami HTTP |
| E2E: ATK i dostęp do chronionych stron | E2E: wyszukiwanie, filtr i przejście do rezerwacji |
| E2E: utworzenie rezerwacji i widok Bookings | E2E: pusty widok i błąd Bookings |

## Zaobserwowane rozbieżności do zapisania jako defekty

- `Location` nie renderuje pola Country, mimo że wymagają go wymagania projektu.
- Logowanie ATK w UI zapisuje token bez weryfikacji odpowiedzi, a obecna logika nie wymusza uwierzytelnienia przy wyświetlaniu Bookings; wymaganie deklaruje ochronę rezerwacji i danych użytkownika.
- Wymaganie Location Search mówi o przyciskach radiowych, natomiast UI renderuje `Form.Check` jako checkboxy. Warto ustalić właściwe zachowanie, bo wybór wielu kategorii może być zamierzony.
- Implementacja `View Bookings` nie pokazuje statusu rezerwacji, chociaż wymaganie wymienia go w szczegółach.
- Backend przechowuje rezerwacje wyłącznie w pamięci, więc dane znikają po restarcie; API nie uwierzytelnia dostępu. To nie spełnia w pełni celu zapisywania podróży i ochrony danych.
- Walidator konfliktów traktuje wspólny dzień graniczny jako nakładanie się rezerwacji. Wymaganie mówi o tych samych dniach, ale semantykę pobytów (czy wyjazd i kolejny przyjazd tego samego dnia są dozwolone) trzeba doprecyzować.
