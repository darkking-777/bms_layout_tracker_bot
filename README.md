# BMS layout API

Standalone Java 17 / Spring Boot project implementing the request and decoder
from the linked reference. The upstream endpoint is undocumented and its live
behavior has not been verified. Use only where access is permitted.

## Request

Run `./request-layout.ps1` in PowerShell to send the reference request with
curl.exe. The sample venue is ALUC and session is 8032. The show URL is the
Referer. The POST returns the upstream response, which may contain encoded data.

## Run the API

From this directory, run `mvn test` and `mvn spring-boot:run`.
The server listens on 127.0.0.1:8081.

PowerShell examples

```powershell
Invoke-RestMethod http://localhost:8081/api/bms/seat-layout
Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/bms/seat-layout -ContentType application/json -Body '{"showUrl":"https://in.bookmyshow.com/movies/HYD/seat-layout/ET00526336/ALUC/8032/20261220"}'
```

GET uses `BMS_SHOW_URL` or the sample in application.yml. POST accepts a
validated BMS seat-layout URL and extracts the venue and session. The service
posts the reference form fields and headers to the fixed upstream host.
It Base64-decodes strData, decrypts with the reference AES-CBC key and zero IV,
removes padding and parses the row and seat fields. The JSON response includes
the decoded text, raw seat codes and parsed seats.

Only codes 1 and 4 are marked AVAILABLE_BY_REFERENCE. Other codes remain
OTHER_UNVERIFIED. These meanings and the decoder have not been validated against
a live response. The API returns 502 on upstream or decoding failure and 400
for an invalid show URL. It has no polling or Telegram integration.

The sample test encrypts synthetic data to check the decoder. It does not
establish that the upstream service currently uses this format.

## Available-seat changes

GET and POST /api/bms/seat-layout fetch the layout and return newlyAvailableSeats,
the difference between the current available seats and the previous successful
check for the same event, venue, session and date. The first check returns all
currently available seats with firstCheck set to true. An empty difference returns
an empty list. Seats that disappear from availability are removed from the saved
list, so they can be reported again when they reopen.

The latest available list is saved to ./data/state.json by default. Set
BMS_STATE_FILE to change the location. Failed fetches, decoding or state writes
do not return a successful result. The file is updated using a temporary file
and atomic move where supported. This file store is intended for one application
instance. Each request performs a fresh fetch. Availability uses the reference's
unverified status codes 1 and 4.
## Center-seat filter

The filter is enabled by default. It selects the middle 3 rows and the middle
4 numbered seats in each row, using decoded layout order. Configure
`bms.center-filter.rows` and `bms.center-filter.seats-per-row` in application.yml
or set BMS_CENTER_ROWS and BMS_CENTER_SEATS_PER_ROW. Set
BMS_CENTER_FILTER_ENABLED=false to return all newly available seats.

The API returns newly available seats within the selected area. availableSeatCount
counts all available seats and preferredAvailableSeatCount counts available seats
in the selected area. State still stores all available seats, so changing the
filter does not re-alert for seats that were already available.

The decoded layout does not provide verified physical coordinates. The filter
approximates the center using row and seat order, including unnumbered placeholders
when present. It cannot account for screen position, uneven sections or missing
aisle information. Ties favor the earlier layout position.
## Separate layout endpoints

- GET or POST /api/bms/seat-layout/center returns available seats in the center area.
- GET or POST /api/bms/seat-layout/all returns all available seats.
- /api/bms/seat-layout remains an alias for the center endpoint.

POST accepts the same showUrl JSON as before. Responses include availableSeats
for the current check and newlyAvailableSeats for changes since the previous
successful call to that endpoint. Each endpoint tracks its own state.
JSON is indented by default. Existing state entries without endpoint suffixes
are retained but the first call to each new endpoint establishes its own state.