# Exchange Simulator

En handelssimulator.

## Projektstruktur

```
exchange-simulator/
├── src_2/
│   ├── Main.java                 # Startpunkt (server, batch, demo)
│   ├── api/                      # HTTP-API
│   │   ├── Exchange.java         # Server på port 8080
│   │   ├── Dashboard.java        # Serverar frontendens HTML, CSS och JavaScript
│   │   ├── Orders.java           # POST /orders och GET /orders
│   │   └── Trades.java           # GET /trades
│   ├── engine/
│   │   ├── MatchingEngine.java   # Validering, matchning, persistens
│   │   └── domain/               # Order, OrderBook, Trade, JSON-parser
│   ├── simulator/
│   │   ├── OrderSimulator.java   # Slumpordrar (direkt eller via HTTP)
│   │   └── MarketPrice.java      # Senaste pris från Yahoo Finance
│   └── serialization/
│       └── JsonSerializer.java
├── web/
│   ├── index.html               # Webbgränssnitt
│   ├── style.css                # Layout och utseende
│   └── app.js                   # Gränssnittets interaktioner och API-anrop
├── start.ps1                    # Bygger och startar på Windows
├── data/
│   ├── orders.json               # Aktiva ordrar i orderboken
│   └── trades.json               # Affärshistorik
└── out/                          # Kompilerade klasser (skapas vid build)
```

## Bygga

Kör från projektroten `exchange-simulator/`:

```bash
javac -d out \
  src_2/engine/domain/*.java \
  src_2/engine/*.java \
  src_2/serialization/*.java \
  src_2/api/*.java \
  src_2/simulator/*.java \
  src_2/Main.java
```

Frontendens filer i `web/` behöver inget separat byggsteg. `Dashboard.java` ingår i
byggkommandot genom `src_2/api/*.java`. För Windows finns även startskriptet under
**Starta frontend** nedan.

## Köra

Alla kommandon använder classpath `out`:

| Kommando | Vad det gör |
|----------|-------------|
| `java -cp out Main` | Startar HTTP-server och frontend på [http://localhost:8080](http://localhost:8080) |
| `java -cp out Main 10` | Genererar 10 slumpordrar direkt mot motorn (ingen server). Priset är senaste kursen från Yahoo Finance. |
| `java -cp out Main --simulate 10 1000` | Startar servern, skickar ordrar via HTTP i 10 s (1 order/sek) och stänger |

Priset hämtas från Yahoo Finance. Om anropet misslyckas slumpas priset mellan 95 och 105.

Kör från projektroten så att servern hittar `web/` och `data/`. Stoppa den vanliga
servern innan batchläget eller `--simulate` körs, eftersom de använder samma datafiler
och HTTP-demon startar en egen server. Starta sedan `java -cp out Main` för att se
resultatet i frontend.

I frontend kan du lägga limitorder, se orderbok, avslutsdiagram och affärshistorik
samt välja instrument. **Play/Pause**, **Step once** och **Order interval** styr
webbläsarens ordergenerator. Den utgår från orderboken eller senaste avslutet, med
startpris 100 på en tom marknad, och hämtar inte Yahoo-priser som Java-demon ovan.

### API

Frontend använder samma endpoints nedan. `GET /` visar webbgränssnittet.

**Hur man kan testa att lägga en order** – `POST /orders`:

```bash
curl -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{"request_id":"550e8400-e29b-41d4-a716-446655440000","account_id":100001,"symbol":"AAPL","side":"buy","price":100,"quantity":10}'
```

Svar: Ordern utskriven.

**Hämta orderboken** – `GET /orders`:

```bash
curl http://localhost:8080/orders
```

Svar: Skriver ut orderboken i JSON. Om ingen order ligger i boken returneras `[]`.

**Hämta affärer** – `GET /trades`:

```bash
curl http://localhost:8080/trades
```

Svar: Skriver ut alla trades.


## Testa

Projektet har inget separat testramverk (JUnit m.m.). Verifiera manuellt så här:

1. **Bygg** enligt kommandot ovan.
2. **Batch:** `java -cp out Main 10` – kontrollera att rader skrivs ut med `PENDING` för ordrar som blir kvar i orderboken, `ACCEPTED` för fullt matchade ordrar och att `data/orders.json` och `data/trades.json` uppdateras.
3. **Server + demo:** `java -cp out Main --simulate 5 1000` – ska avslutas utan fel och logga `Sent order … HTTP 200`.
4. **API:** Starta `java -cp out Main` i en terminal. 

    I en annan terminal:
   - `curl http://localhost:8080/orders` (aktiva ordrar, eller `[]`)
   - `curl http://localhost:8080/trades` (tom lista eller befintlig historik)
   - Skicka en köp- och en säljorder med samma symbol och överlappande pris
   - Hämta `/trades` igen och bekräfta att en affär tillkommit

5. **Frontend:** Öppna [http://localhost:8080](http://localhost:8080) medan servern körs.
   Börja med en tom orderbok, välj AAPL och låt simuleringen vara pausad.
   Lägg en säljorder på 12 aktier till pris 99 med konto 100001 och därefter en
   köporder på 20 aktier till limitpris 100 med konto 100002. Kontrollera att 12
   aktier avslutas till 99, att säljordern försvinner och att 8 aktier ligger kvar
   som köporder till 100. Kontrollera även diagrammet, affärslistan och förklaringen
   under **Execution details**.
6. **Frontendens simulering:** Testa **Step once**, **Play/Pause** och **Order interval**.
   Växla instrument och kontrollera att rätt orderbok och affärer visas. Slumporder
   behöver inte alltid leda till avslut.
7. **Sparade data:** Stoppa och starta servern och kontrollera att order och affärer
   finns kvar. För ett nytt tomt test, stoppa servern och byt namn på `data/` till
   ett ledigt säkerhetskopienamn innan du startar igen. Testdata följer inte med Git.

## Starta frontend

Kör från projektroten. På Windows kan du bygga och starta servern med PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\start.ps1
```

På macOS/Linux bygger du enligt instruktionerna ovan och startar med `java -cp out Main`.
Öppna sedan [http://localhost:8080](http://localhost:8080) i webbläsaren.
Låt terminalen vara igång medan du använder gränssnittet. Stoppa servern med Ctrl+C.
