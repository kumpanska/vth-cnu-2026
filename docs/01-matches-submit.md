# UML Activity Diagram: Подача результатів матчу (`POST /api/v1/matches/submit`)

Наскрізна діаграма діяльності з доріжками відповідальності (Swim Lanes) описує оркестрацію запиту подачі результатів матчу між клієнтським застосунком (`Frontend SPA (Client)`), мікросервісами (`match-analytics-service`, `roster-service`, `rank-calculator-service`) та базою даних (`analytics_db`).

![UML Activity Diagram — POST /api/v1/matches/submit](./01-matches-submit.png)

## Код діаграми (Mermaid)

```mermaid
flowchart TD
    subgraph Client ["Frontend SPA (Client)"]
        startNode((Start)) --> fillForm["Заповнює форму результатів матчу<br/>та натискає 'Submit Match'"]
        fillForm --> sendPost["Надсилає POST /api/v1/matches/submit<br/>(Header: Authorization: Bearer JWT, JSON body)"]
        err401["Отримує 401 Unauthorized / 403 Forbidden"] --> stop401(((Stop)))
        err400["Отримує 400 Bad Request"] --> stop400(((Stop)))
        err409["Отримує 409 Conflict"] --> stop409(((Stop)))
        err500["Отримує 500 Internal Server Error"] --> stop500(((Stop)))
        ok200["Отримує 200 OK та відображає результат"] --> stop200(((Stop)))
    end

    subgraph Analytics ["match-analytics-service"]
        sendPost --> receiveReq["Приймає HTTP-запит у MatchController"]
        receiveReq --> checkJwt{"JWT-токен валідний?"}
        checkJwt -- "[ні]" --> authErr["Формує помилку авторизації"]
        authErr --> err401
        checkJwt -- "[так]" --> callGetRoster["Викликає GET /api/v1/rosters/{rosterId}"]

        returnRoster --> checkStatus{"Статус ростеру?"}
        checkStatus -- "[DRAFT або не знайдено]" --> ruleErr["Формує помилку бізнес-правила"]
        ruleErr --> err400
        checkStatus -- "[ARCHIVED]" --> conflictErr["Формує помилку конфлікту стану"]
        conflictErr --> err409
        checkStatus -- "[LOCKED]" --> callCalc["Викликає POST /api/v1/ranks/calculate"]

        returnCalc --> callArchive["Викликає POST /api/v1/rosters/{rosterId}/archive"]
        returnArchive --> saveMatch["Зберігає результат матчу в БД"]

        checkDb{"Збереження в БД успішне?"}
        checkDb -- "[помилка збереження]" --> compensate["Компенсаційний відкат:<br/>POST /api/v1/rosters/{rosterId}/unarchive"]
        returnUnarchive --> serverErr["Формує помилку сервера"]
        serverErr --> err500

        checkDb -- "[успіх]" --> buildResp["Формує відповідь (matchId, deltaRR, tierStatus)"]
        buildResp --> ok200
    end

    subgraph Roster ["roster-service"]
        callGetRoster --> findRoster["Шукає ростер за rosterId"]
        findRoster --> returnRoster["Повертає дані ростеру або 404 Not Found"]

        callArchive --> setArchived["Змінює статус ростеру LOCKED -> ARCHIVED"]
        setArchived --> returnArchive["Повертає 204 No Content"]

        compensate --> setDraft["Відкочує статус ростеру ARCHIVED -> DRAFT"]
        setDraft --> returnUnarchive["Підтверджує відкат статусу"]
    end

    subgraph Rank ["rank-calculator-service"]
        callCalc --> calcRank["Розраховує deltaRR та tierStatus"]
        calcRank --> returnCalc["Повертає 200 OK (результат розрахунку)"]
    end

    subgraph DB ["analytics_db"]
        saveMatch --> insertDb["Виконує INSERT запису матчу"]
        insertDb --> checkDb
    end
```