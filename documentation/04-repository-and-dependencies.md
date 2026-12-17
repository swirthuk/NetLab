# 04. Репозиторий, модули, зависимости и запуск

## 1. Базовая версия инструментов

Версии проверены по официальным источникам на 16.12.2026. Точные версии транзитивных зависимостей фиксируются Maven BOM и `package-lock.json`, а не выписываются вручную.

| Инструмент | Версия | Комментарий |
|---|---|---|
| JDK | 25 (LTS) | Требование проекта; проверено: Spring Boot 4.2.0 поддерживает Java 17…27 |
| Spring Boot | 4.2.0 | Актуальная стабильная версия; управляет Spring Framework 7.1.0, Security 7.2.0, Hibernate 7.4.15, Flyway 12.11.0, JUnit Jupiter 6.1.3 |
| Maven | 3.9+ | В репозиторий добавляется Maven Wrapper (`mvnw`, `mvnw.cmd`) |
| MySQL | 8.4 LTS | Docker-образ `mysql:8.4`; соответствует требованию MySQL 8 |
| Node.js | 24 LTS | Удовлетворяет требованиям Vite 8 (`>=22.12`) и React Router 7 (`>=20`) |
| React / React DOM | 19.3.1 | Актуальная версия на момент проектирования |
| Vite | 8.4.4 | Шаблон `react-ts` |
| TypeScript | 7.0.2 | Зафиксирована в `package-lock.json`; проверено `tsc -b` в составе `npm run build` |
| React Flow | `@xyflow/react` 13.1.0 | Подключается только на этапе конструктора топологии (спринт 2), когда реально используется |
| React Router | `react-router-dom` 7.18.7 | Нужен для страниц входа, проектов, рабочей области и лабораторных |
| Vitest / React Testing Library / jsdom | 5.1.2 / 16.3.3 / 31.3.0 | Тестирование Frontend; `@testing-library/jest-dom` 8.0.0, `@testing-library/dom` 10.4.2 |
| JUnit Jupiter | 6.1.3 из BOM Boot | Развитие JUnit 5; см. решение № 2 в документе 01 |

## 2. Структура Git-репозитория

```text
NetLab/
├─ .editorconfig
├─ .gitattributes
├─ .gitignore
├─ .env.example
├─ README.md
├─ compose.yml                       # MySQL для разработки и интеграционных тестов
├─ pom.xml                           # Maven-агрегатор и родительский POM
├─ mvnw / mvnw.cmd / .mvn/           # Maven Wrapper
│
├─ simulation-engine/                # Чистый Java-модуль без инфраструктурных зависимостей
│  ├─ pom.xml
│  └─ src/
│     ├─ main/java/com/netlab/engine/
│     │  ├─ SimulationEngine.java    # появится на этапе 4
│     │  ├─ limits/EngineLimits.java # появляется уже в спринте 1
│     │  ├─ scenario/                # входная модель: устройства, интерфейсы, каналы, маршруты
│     │  ├─ event/                   # события очереди и трассировки
│     │  ├─ scheduler/               # приоритетная очередь и виртуальные часы
│     │  ├─ runtime/                 # runtime-состояние устройств и пакетов
│     │  ├─ protocol/                # Ethernet, ARP, IPv4, ICMP
│     │  ├─ operation/               # ping/tracert-операции
│     │  └─ snapshot/                # снимки для терминала
│     └─ test/java/com/netlab/engine/
│
├─ backend/                          # Spring Boot приложение, модульный монолит
│  ├─ pom.xml
│  └─ src/
│     ├─ main/java/com/netlab/backend/
│     │  ├─ NetLabApplication.java
│     │  ├─ common/                  # ошибки Problem Details, конфигурация, общие web-компоненты
│     │  ├─ auth/                    # api, application, domain, persistence
│     │  ├─ project/
│     │  ├─ device/
│     │  ├─ simulation/              # сессии, runner, WebSocket-адаптер (этапы 4, 7)
│     │  ├─ terminal/                # парсер, реестр команд, форматтеры (этап 6)
│     │  ├─ learning/                # каталог, проверки, результаты (этап 9)
│     │  └─ ai/                      # контекст, провайдер, предложения (этап 10)
│     ├─ main/resources/
│     │  ├─ application.yml
│     │  └─ db/migration/            # Flyway: V1__..., V2__..., ...
│     └─ test/java/com/netlab/backend/
│
├─ frontend/
│  ├─ package.json
│  ├─ package-lock.json
│  ├─ vite.config.ts                 # proxy /api и /ws, настройка Vitest
│  ├─ tsconfig.json / tsconfig.app.json / tsconfig.node.json
│  ├─ index.html
│  └─ src/
│     ├─ main.tsx
│     ├─ app/                        # router, providers, AppLayout, глобальные стили и токены темы
│     ├─ pages/                      # LoginPage, ProjectsPage, WorkspacePage, LabsPage
│     ├─ features/
│     │  ├─ auth/
│     │  ├─ projects/
│     │  ├─ topology/                # React Flow, палитра, кабели (спринт 2+)
│     │  ├─ devices/                 # панель свойств устройства
│     │  ├─ simulation/              # WS-клиент, управление сессией, состояние
│     │  ├─ terminal/                # ввод/вывод команд
│     │  ├─ visualization/           # очередь событий, анимация, журнал
│     │  ├─ labs/
│     │  └─ ai/
│     ├─ shared/
│     │  ├─ api/                     # fetch-обёртка, CSRF, Problem Details
│     │  ├─ ui/                      # кнопки, панели, поля, индикаторы
│     │  └─ lib/                     # небольшие общие функции
│     └─ test/setup.ts
│
├─ docker/
│  └─ mysql/init/01-create-test-db.sql  # создание схемы netlab_test при первой инициализации тома
│
└─ documentation/                    # эта папка
```

Правила структуры:

- В корне нет бизнес-кода. `backend` и `simulation-engine` — независимые Maven-модули; `frontend` собирается npm.
- Документация и инфраструктурные файлы не смешиваются с исходниками.
- `frontend/src/features/*` создаются по мере реализации; в спринте 1 присутствуют только `auth`, `projects` и необходимые `shared`/`app`/`pages`. Пустые каталоги «на будущее» не создаются.
- В `simulation-engine` пакеты `runtime`, `protocol`, `event`, `operation`, `snapshot` появляются на этапах 4–5 вместе с реальным кодом. В спринте 1 создаётся только `EngineLimits` и тесты к нему.

## 3. Maven-модули

```text
netlab-parent (pom, parent = spring-boot-starter-parent 4.2.0)
├─ netlab-simulation-engine (jar)
└─ netlab-backend (jar, spring-boot-maven-plugin repackage)
```

### 3.1. Родительский `pom.xml`

- `groupId`: `com.netlab`, `artifactId`: `netlab-parent`, `version`: `0.1.0-SNAPSHOT`.
- Наследует `spring-boot-starter-parent:4.2.0`.
- `<java.version>25</java.version>`, `<maven.compiler.release>25</maven.compiler.release>`.
- `<modules>`: `simulation-engine`, `backend`.
- Настройки кодировки UTF-8, Surefire/Failsafe — из Boot parent; профиль `integration` добавляет Failsafe для `*IT.java`.

Наследование от Boot parent не добавляет Spring в classpath движка: оно влияет только на управление версиями и плагинами. Компилируемый модуль `simulation-engine` не объявляет Spring-зависимостей и не импортирует их.

### 3.2. `netlab-simulation-engine`

```xml
<dependencies>
  <dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <scope>test</scope>
  </dependency>
</dependencies>
```

- Нет compile/runtime-зависимостей.
- Нет Spring, JPA, Jackson, WebSocket, HTTP-клиентов, логирования через SLF4J.
- Для проверки изоляции в спринте 1 и позже используется `mvn -pl simulation-engine dependency:tree` и отсутствие запрещённых импортов в коде.
- `EngineLimits` (record с валидацией диапазонов) — первая реальная часть движка, появляется уже в спринте 1 вместе с unit-тестами.

### 3.3. `netlab-backend`

Зависимости, добавляемые по мере реального использования:

| Зависимость | Область | Зачем нужна | Когда появляется |
|---|---|---|---|
| `com.netlab:netlab-simulation-engine` | compile | Использование движка | Спринт 1 (модуль создаётся), реальные вызовы — этап 4 |
| `spring-boot-starter-webmvc` | compile | REST, Spring MVC, Jackson 3 (`tools.jackson`), Tomcat | Спринт 1 |
| `spring-boot-starter-data-jpa` | compile | JPA/Hibernate, репозитории | Спринт 1 |
| `spring-boot-starter-validation` | compile | Bean Validation для DTO | Спринт 1 |
| `spring-boot-starter-security` | compile | Аутентификация, BCrypt, CSRF, заголовки безопасности | Спринт 1 |
| `spring-boot-starter-flyway`, `flyway-mysql` | compile | Автоконфигурация Flyway в Boot 4.2 и поддержка MySQL | Спринт 1 |
| `mysql-connector-j` | runtime | JDBC-драйвер | Спринт 1 |
| `spring-boot-starter-test` | test | JUnit Jupiter, AssertJ, Mockito, Spring Test | Спринт 1 |
| `spring-boot-webmvc-test` | test | Автоконфигурация MockMvc в Boot 4.2 (`@AutoConfigureMockMvc`) | Спринт 1 |
| `spring-boot-starter-websocket` | compile | WebSocket-сессии симуляции | Этап 7, когда появляется реальный endpoint (в спринте 1 не подключается) |

`spring-boot-starter-web` не используется: в Boot 4.2 он устарел в пользу `spring-boot-starter-webmvc`. Отдельный `spring-security-test` не подключался: API-тесты проходят через реальные фильтры безопасности и MockMvc, а не через mock-аутентификацию. Jackson в Boot 4.2 — третьей версии, поэтому тестовый `ObjectMapper` импортируется из `tools.jackson.databind`, а не из `com.fasterxml.jackson.databind`.

### 3.4. Что сознательно не добавляется

| Библиотека/инструмент | Почему не нужна сейчас |
|---|---|
| Lombok | Скрывает код и требует настройки IDE/компилятора; Java records и явные методы понятнее студенту |
| MapStruct | Преобразования DTO↔домен↔движок немногочисленны и пишутся явно |
| Spring Actuator, Swagger/OpenAPI | Не требуются для функциональности; health-проверка реализуется небольшим контроллером |
| Testcontainers | На старте достаточно compose-контейнера MySQL и отдельной схемы `netlab_test`; вопрос добавится, если появится CI и потребуется полностью изолированная БД на каждый запуск |
| Redis, кэш-серверы, брокеры | Версия 1 — один экземпляр Backend; сессии и лимиты в памяти |
| Вендорский SDK ИИ | Достаточно HTTP-клиента Spring; ключ и модель конфигурируются |
| Axios | Нативный `fetch` покрывает потребности |
| Redux/Zustand для состояния приложения | Контекст React и хуки достаточны; Zustand уже используется внутри React Flow и не является нашей зависимостью |
| Tailwind/UI-kit/анимационная библиотека | Собственная тёмная тема на CSS-переменных и CSS-модулях; анимации на CSS/SVG |
| Отдельная библиотека для графиков/пакетов | Визуализация строится на SVG-оверлее поверх React Flow |

## 4. Backend: правила модулей

- Пакеты верхнего уровня: `auth`, `project`, `device`, `simulation`, `terminal`, `learning`, `ai`, `common`.
- Внутри модуля — `api`, `application`, `domain`, `persistence` (там, где нужны). Публичные межмодульные порты размещаются в `api` или `application.port`.
- Контроллеры и WebSocket-адаптеры не содержат бизнес-правил; сервисы не возвращают JPA-сущности наружу.
- Транзакция охватывает только работу с БД. Загрузка снимка для симуляции выполняется в короткой read-only транзакции; сам движок и тики работают вне транзакции.
- `simulation` не обращается к репозиториям `device` напрямую: получает снимок через публичный сервис модуля `device`.
- Циклические зависимости модулей запрещены. Если появляется потребность в обратном вызове, вводится порт на стороне вызываемого модуля.

## 5. Frontend: структура и зависимости

### 5.1. Зависимости

**Спринт 1 (реально используются):**

- runtime: `react`, `react-dom`, `react-router-dom`;
- dev: `vite`, `@vitejs/plugin-react`, `typescript`, `@types/react`, `@types/react-dom`, `@types/node`, `vitest`, `jsdom`, `@testing-library/react`, `@testing-library/dom`, `@testing-library/jest-dom`. Точные версии зафиксированы в `frontend/package.json` и `frontend/package-lock.json`.

**Добавляются позже:**

- `@xyflow/react` — в спринте 2, когда начинается реальный редактор топологии. Заранее не устанавливается.
- `@testing-library/user-event` — только если сценарии ввода в формах станут заметно сложнее; до этого используется `fireEvent` из RTL.

### 5.2. Организация кода

- `app/` — маршрутизатор, провайдеры, общий каркас, тема.
- `pages/` — композиция страниц из feature-компонентов; страница не содержит сетевой логики.
- `features/<name>/` — компоненты, хуки, API-функции и типы конкретной возможности.
- `shared/` — переиспользуемые UI-примитивы, REST-клиент, обработка Problem Details, утилиты.
- Состояние: локальное состояние компонентов, контекст для аутентификации и активной симуляции, `useReducer` для сложного состояния рабочей области. Глобальный store не вводится.
- Стили: CSS-переменные для цветов/отступов/типографики, CSS Modules для компонентов, глобальный `reset` и токены тёмной темы.
- API: тонкая обёртка над `fetch`:
  - добавляет заголовок `X-XSRF-TOKEN` для небезопасных методов;
  - обрабатывает `application/problem+json`;
  - не скрывает ошибки и не подменяет их фиктивными данными.
- WebSocket-клиент появится на этапе 7 в `features/simulation`: одно соединение на сессию, обработка `requestId`, очередь воспроизведения трассировки, переподключение в пределах разрешённого окна.

### 5.3. Компоновка рабочего пространства

На этапе 1–2 реализуется каркас:

- верхняя панель: проект, состояние сохранения/версия, управление симуляцией;
- левая панель: каталог устройств;
- центр: React Flow;
- правая панель: свойства выбранного устройства/кабеля;
- нижняя панель с вкладками: «Терминал», «События», «Передача пакетов».

До появления реальных данных панели не наполняются фиктивными устройствами и событиями. В спринте 1 существует только страница проектов и аутентификация.

## 6. Конфигурация и секреты

### 6.1. Переменные окружения

`.env.example` содержит только примеры и коммитится; `.env` игнорируется Git.

| Переменная | Назначение |
|---|---|
| `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Инициализация контейнера MySQL |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Подключение Backend к MySQL; переменные обязательны |
| `SERVER_PORT` | Порт Backend; по умолчанию `8080` |
| `NETLAB_AI_ENABLED` | `false` по умолчанию; в спринте 1 не используется, зарезервирована |
| `NETLAB_AI_BASE_URL`, `NETLAB_AI_API_KEY`, `NETLAB_AI_MODEL` | Параметры OpenAI-совместимого провайдера на будущее; ключ только на сервере |
| `NETLAB_SESSION_COOKIE_SECURE` | `true` при работе за HTTPS; по умолчанию `false` |
| `NETLAB_TEST_DB_URL` | JDBC URL тестовой БД для `-Pintegration`; по умолчанию `127.0.0.1:3306/netlab_test` |
| `NETLAB_TEST_DB_USERNAME` | Пользователь тестовой БД; по умолчанию `netlab` |
| `NETLAB_TEST_DB_PASSWORD` | Пароль тестовой БД; обязателен для `-Pintegration`, значения по умолчанию нет |

Правила:

- Пароли и ключи не попадают в `application.yml`, исходники, сообщения коммитов, логи и Frontend.
- В коде нет `VITE_*`-переменных с секретами. Vite-переменные по умолчанию попадают в клиентский бандл.
- Для локального запуска Backend переменные задаются в окружении терминала/IDE. Docker Compose читает `.env` из корня.
- `application.yml` использует только безопасные значения по умолчанию для несекретных параметров; отсутствие пароля БД приводит к понятной ошибке старта, а не к подключению с пустым паролем.

### 6.2. Docker Compose (разработка)

Фактический `compose.yml`:

```yaml
services:
  db:
    image: mysql:8.4
    environment:
      MYSQL_DATABASE: ${MYSQL_DATABASE}
      MYSQL_USER: ${MYSQL_USER}
      MYSQL_PASSWORD: ${MYSQL_PASSWORD}
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PASSWORD}
    command:
      - --character-set-server=utf8mb4
      - --collation-server=utf8mb4_0900_ai_ci
    ports:
      - "127.0.0.1:3306:3306"
    volumes:
      - netlab_mysql_data:/var/lib/mysql
      - ./docker/mysql/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "mysqladmin ping -h 127.0.0.1 -uroot -p$$MYSQL_ROOT_PASSWORD --silent"]
      interval: 5s
      timeout: 3s
      retries: 20

volumes:
  netlab_mysql_data:
```

- Порт MySQL доступен только на loopback.
- `docker/mysql/init/01-create-test-db.sql` создаёт при первой инициализации тома отдельную схему `netlab_test` и выдаёт приложению права на неё. Скрипт не содержит паролей.
- Схема `netlab` создаётся образом MySQL; таблицы в обеих схемах создаёт Flyway.
- Backend и Frontend на этом этапе запускаются локально; контейнеризация приложений — отдельный инфраструктурный этап.
- В окружении, где готовился спринт 1, Docker отсутствовал, поэтому `docker compose` не запускался. Проверка MySQL/Flyway выполнена на локальном MySQL 8.0.46 (порт `3307`, базы `netlab` и `netlab_test`, пользователь `netlab`).

## 7. Команды

Команды приведены для PowerShell в Windows; для Linux/macOS используются `./mvnw` и экспорт переменных окружения. Полный сценарий нового запуска описан в корневом [README.md](../README.md).

### 7.1. Проверка окружения

```powershell
java -version
.\mvnw.cmd -v
node -v
npm -v
git --version
docker --version
docker compose version
```

Ожидается: Java 25, Maven 3.9+ (Wrapper скачивает 3.10.2), Node 24 LTS или новее, npm, Git, Docker Compose v2 (если используется Docker).

### 7.2. Конфигурация окружения

```powershell
Copy-Item .env.example .env
# Открыть .env и задать локальные пароли; файл не коммитится
```

В PowerShell переменные для Backend задаются явно (значения из `.env`):

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:3306/netlab?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false'
$env:SPRING_DATASOURCE_USERNAME = 'netlab'
$env:SPRING_DATASOURCE_PASSWORD = '<пароль>'
```

`allowPublicKeyRetrieval=true&useSSL=false` нужны для локального подключения к MySQL 8 без TLS; при развёртывании за HTTPS/TLS параметры подключения задаются отдельно.

### 7.3. Запуск MySQL

```powershell
docker compose config
docker compose up -d db
docker compose ps
docker compose logs -f db
```

Остановка без потери данных: `docker compose down`. Полное удаление локальной БД (осторожно, уничтожает данные): `docker compose down -v`. При отсутствии Docker используется локальный MySQL 8; создание баз и пользователя описано в README.

### 7.4. Запуск Backend

```powershell
.\mvnw.cmd -DskipTests install
.\mvnw.cmd -pl backend spring-boot:run
```

Либо собрать и запустить jar:

```powershell
.\mvnw.cmd -DskipTests package
java -jar backend/target/netlab-backend-0.1.0-SNAPSHOT.jar
```

Backend слушает `http://localhost:8080` (переопределяется `SERVER_PORT`). При старте Flyway применяет миграции, Hibernate работает с `ddl-auto=validate` и не изменяет схему сам. При недоступной БД старт падает с ошибкой подключения Flyway к БД.

### 7.5. Запуск Frontend

```powershell
npm.cmd --prefix frontend install
npm.cmd --prefix frontend run dev
```

Открыть `http://localhost:5173`. Vite проксирует `/api` на `http://localhost:8080` и `/ws` на `ws://localhost:8080` (заготовка для будущих WebSocket-сессий).

### 7.6. Тесты и сборка

```powershell
# Модульные тесты Backend и Engine (MySQL не нужен)
.\mvnw.cmd test

# Проверка изоляции зависимостей Engine
.\mvnw.cmd -pl simulation-engine dependency:tree

# Интеграционные тесты Backend против MySQL (используется только netlab_test)
$env:NETLAB_TEST_DB_PASSWORD = '<пароль пользователя netlab>'
# при необходимости: $env:NETLAB_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3307/netlab_test?...'
.\mvnw.cmd -Pintegration verify

# Тесты Frontend (fetch замокан, реальный Backend не требуется)
npm.cmd --prefix frontend run test -- --run

# Проверка типов и production-сборка Frontend
npm.cmd --prefix frontend run build
```

## 8. Соглашения разработки

- Язык кода и идентификаторов — английский; язык интерфейса — русский; документация — русский.
- Коммиты небольшие и тематические: `chore:`, `docs:`, `feat(engine):`, `test(engine):`, `fix(backend):`.
- Нельзя коммитить `.env`, `target/`, `node_modules/`, `dist/`, логи, файлы IDE и ключи.
- SQL-миграции после применения не редактируются; изменения оформляются новой версией `V<N>__<описание>.sql`.
- Каждый этап заканчивается командами `mvn test`, `npm test`, `npm run build` и ручной проверкой сценария из плана.
