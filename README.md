# Exchange Simulator

En handelssimulator. Programmet tar emot köp- och säljordrar, matchar dem mot varandra och sparar resultatet i två JSON-filer i mappen `data/`:

- `data/orders.json` – aktiva ordrar som ligger kvar i orderboken och väntar på en motpart.
- `data/trades.json` – genomförda affärer där en köp- och en säljorder har matchats.

## Projektstruktur

```
exchange-simulator/
├── src_2/
│   ├── Main.java                 # Startpunkt (server, batch, demo)
│   ├── api/                      # HTTP-API
│   │   ├── Exchange.java         # HTTP-server på port 8080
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

## Förberedelser

Öppna en terminal i projektmappen `exchange-simulator` och kompilera koden:

```bash
javac -d out \
  src_2/engine/domain/*.java \
  src_2/engine/*.java \
  src_2/serialization/*.java \
  src_2/api/*.java \
  src_2/simulator/*.java \
  src_2/Main.java
```

På Windows kan du i stället köra `start.ps1`, som både kompilerar koden och startar HTTP-servern. Det ersätter då kompileringen ovan och Terminal 1 nedan:

```powershell
powershell -ExecutionPolicy Bypass -File .\start.ps1
```

## 1. Kör via terminalen (utan webbgränssnitt)

Här använder du två terminalfönster: ett som kör den inbyggda HTTP-servern i Java och ett som skickar anrop till den med `curl`.

**Terminal 1 – Starta HTTP-servern**

Kör från mappen `exchange-simulator` och låt terminalen vara öppen (stoppa med Ctrl+C):

```bash
java -cp out Main
```

När HTTP-servern är igång skrivs `Listening on http://localhost:8080` ut.

**Terminal 2 – Skicka ordrar och läs av resultatet**

Öppna en ny terminal och kör kommandona nedan i tur och ordning.

1. Lägg en säljorder som väntar i orderboken på en köpare:

```bash
curl -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{"request_id":"11111111-1111-4111-8111-111111111111","account_id":100001,"symbol":"AAPL","side":"sell","price":100,"quantity":10}'
```

Om det inte redan finns någon köporder med pris `100` eller högre får du tillbaka `"status": "pending"`, vilket betyder att ordern nu ligger i orderboken. Fältet `order_id` i svaret är det unika id som programmet skapade för ordern.

2. Lägg en köporder till samma pris så att den matchas mot säljordern:

```bash
curl -X POST http://localhost:8080/orders \
  -H "Content-Type: application/json" \
  -d '{"request_id":"22222222-2222-4222-8222-222222222222","account_id":100002,"symbol":"AAPL","side":"buy","price":100,"quantity":10}'
```

Du får tillbaka `"status": "accepted"`, vilket betyder att alla 10 aktier gick till avslut.

3. Visa genomförda affärer (läser `data/trades.json`):

```bash
curl http://localhost:8080/trades
```

I svaret ser du den nya affären med `trade_id`, priset `100`, antalet `10` samt köparens och säljarens `order_id` och kontonummer.

4. Visa aktiva ordrar som ligger kvar i orderboken (läser `data/orders.json`):

```bash
curl http://localhost:8080/orders
```

Efter de två ordrarna ovan blir svaret `[]`, eftersom båda ordrarna matchades helt och inga aktier finns kvar i orderboken. En order som ännu inte har matchats mot någon motpart syns här.

**Återställa till tom orderbok och tom affärshistorik**

Om `data/orders.json` redan innehåller gamla ordrar kan säljordern på pris `100` matchas mot dem i stället. Om du vill börja om från noll, stoppa HTTP-servern med Ctrl+C och rensa båda JSON-filerna i mappen `exchange-simulator`:

```bash
printf '[]\n' > data/orders.json
printf '[]\n' > data/trades.json
```

Starta sedan HTTP-servern igen och kör `curl`-kommandona på nytt.

## 2. Kör med webbgränssnittet

**Terminal 1 – Starta HTTP-servern**

Kör från mappen `exchange-simulator` och låt terminalen vara öppen (stoppa med Ctrl+C):

```bash
java -cp out Main
```

Öppna sedan [http://localhost:8080](http://localhost:8080) i webbläsaren. Sidan laddas från den lokala HTTP-servern och hämtar automatiskt aktuella ordrar och affärer därifrån.

- Lägg först en säljorder med kontonummer `100001`. Sätt priset till lägsta säljpris i orderboken, eller `100` om orderboken är tom.

- Lägg därefter en köporder med kontonummer `100002` och ett pris som är minst lika högt. Affären visas då i affärslistan längst ner och sammanfattas under **Execution details**.

- För att testa med två olika användare kan du öppna [http://localhost:8080](http://localhost:8080) i två webbläsarfönster och använda olika kontonummer, till exempel `100001` i det ena och `100002` i det andra.

- Knappen **Play** i sidopanelen startar en enkel generator i webbläsaren som automatiskt lägger slumpordrar runt det aktuella priset i orderboken. HTTP-servern måste fortfarande vara igång i terminalen.

## Andra startlägen

Båda kommandona nedan läser och skriver till samma JSON-filer (`data/orders.json` och `data/trades.json`) som HTTP-servern. Stoppa därför HTTP-servern med Ctrl+C innan du kör dem.

```bash
java -cp out Main 10
```

Skapar och matchar 10 slumpordrar direkt i Java-programmet, utan att starta någon HTTP-server. Priset hämtas från Yahoo Finance, eller slumpas mellan 95 och 105 om Yahoo inte går att nå.

```bash
java -cp out Main --simulate 10 1000
```

Startar tillfälligt HTTP-servern, skickar en slumporder per sekund via HTTP i 10 sekunder och stänger sedan ner den automatiskt.
