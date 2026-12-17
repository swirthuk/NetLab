# NetLab

NetLab — браузерная учебная платформа для моделирования компьютерных сетей. Студент собирает топологию, настраивает виртуальные устройства и наблюдает, как результат работы определяется конфигурацией сети.

**Текущее состояние: спринт 1 завершён.** Реализован сквозной вертикальный срез:

```text
Браузер → React/Vite → REST API → Spring Security → сервисы → MySQL (Flyway) → обратно в UI
```

## Что реализовано в спринте 1

- **Maven-каркас:** родительский `pom.xml`, модули `simulation-engine` и `backend`, Maven Wrapper, Java 25, Spring Boot 4.2.0.
- **`simulation-engine`:** чистый Java-модуль без Spring, JPA, Jackson, WebSocket и сетевых зависимостей; `EngineLimits` с валидацией и unit-тестами.
- **MySQL и Flyway:** `compose.yml`, `.env.example`, healthcheck, миграция `V1__users_and_projects.sql`, `ddl-auto=validate`, отдельная тестовая схема `netlab_test`.
- **Аутентификация:** регистрация, вход, выход и `GET /api/auth/me`; серверные HTTP-сессии с HttpOnly cookie `NETLAB_SESSION`, CSRF-cookie `XSRF-TOKEN` и заголовок `X-XSRF-TOKEN`; BCrypt (strength 12); JSON `401`/`403` в формате Problem Details; защита от session fixation.
- **Проекты:** список, создание, просмотр, переименование и удаление; изоляция проектов по владельцу; оптимистическая версия `expectedVersion`; коды `404 PROJECT_NOT_FOUND`, `409 PROJECT_NAME_TAKEN`, `409 PROJECT_VERSION_CONFLICT`.
- **Frontend:** React 19 + TypeScript + Vite, тёмная тема на CSS-переменных и CSS Modules, страницы входа/регистрации/проектов, защищённые и гостевые маршруты, REST-клиент на нативном `fetch` с CSRF и разбором Problem Details.
- **Тесты:** JUnit Jupiter и Mockito для Engine и Backend, `BackendApiIT` на Spring Boot Test + MockMvc против MySQL, Vitest + React Testing Library для Frontend.
- **Документация:** проектные документы в [`documentation/`](documentation/README.md), этот README, чек-лист спринта в [`documentation/06-sprint-01-plan.md`](documentation/06-sprint-01-plan.md).

### Что не входит в спринт 1

Топология, устройства, интерфейсы и кабели; React Flow и рабочее пространство; WebSocket и симуляция; терминал; лабораторные; ИИ-советник; админ-панель; OAuth и восстановление пароля; контейнеризация Backend/Frontend; CI/CD; HTTPS. Заглушек и фиктивных данных для этих возможностей нет.

## Структура репозитория

```text
NetLab/
├─ backend/                  # Spring Boot: auth, project, common, health
├─ simulation-engine/        # чистый Java-модуль (в спринте 1 — EngineLimits)
├─ frontend/                 # React + TypeScript + Vite + Vitest
├─ docker/mysql/init/        # создание схемы netlab_test при инициализации тома
├─ documentation/            # проектная документация и план спринта
├─ compose.yml               # MySQL 8.4 для разработки и интеграционных тестов
├─ pom.xml                   # Maven-агрегатор и родительский POM
├─ mvnw / mvnw.cmd / .mvn/   # Maven Wrapper
└─ .env.example              # пример переменных окружения (без секретов)
```

## Требования

| Инструмент | Версия |
|---|---|
| JDK | 25 |
| Maven | 3.9+ (или входящий в репозиторий `mvnw.cmd` / `./mvnw`) |
| Node.js | 24 LTS или новее (проверено на 26.13.0) |
| npm | 11+ |
| MySQL | 8.x (Docker-образ `mysql:8.4` или локальный MySQL 8.0+) |
| Docker Compose v2 | нужен для запуска БД через `compose.yml`; без Docker можно использовать локальный MySQL 8 |

## Быстрый старт

Все команды ниже приведены для PowerShell в Windows. Для Linux/macOS используйте `./mvnw`, `npm` и `export` вместо `$env:`. В Windows PowerShell с ограничительной ExecutionPolicy команда `npm` может быть заблокирована — используйте `npm.cmd` (так и указано в примерах).

### 1. MySQL через Docker Compose

```powershell
Copy-Item .env.example .env
# Откройте .env и задайте локальные пароли MYSQL_PASSWORD, MYSQL_ROOT_PASSWORD
# и такой же пароль в SPRING_DATASOURCE_PASSWORD. Файл .env не коммитится.
docker compose config
docker compose up -d db
docker compose ps
```

Контейнер должен перейти в состояние `healthy`. MySQL доступен только на `127.0.0.1:3306`. При первой инициализации тома скрипт `docker/mysql/init/01-create-test-db.sql` создаёт схему `netlab_test` и выдаёт права пользователю приложения.

Остановка без потери данных: `docker compose down`. Полное удаление тома (разрушительно, удаляет все данные): `docker compose down -v`.

### 2. Альтернатива: локальный MySQL 8 без Docker

Создайте базы и пользователя приложения (пароль выберите сами и используйте его же в переменных окружения):

```sql
CREATE DATABASE netlab CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE netlab_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'netlab'@'127.0.0.1' IDENTIFIED BY '<пароль>';
GRANT ALL PRIVILEGES ON netlab.* TO 'netlab'@'127.0.0.1';
GRANT ALL PRIVILEGES ON netlab_test.* TO 'netlab'@'127.0.0.1';
FLUSH PRIVILEGES;
```

Если MySQL слушает нестандартный порт (например, `3307`), укажите его в `SPRING_DATASOURCE_URL`. Пользователь `root` для работы приложения не используется.

### 3. Backend

Задайте переменные окружения в текущей сессии PowerShell (значения — из вашего `.env` или локальной БД):

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:3306/netlab?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false'
$env:SPRING_DATASOURCE_USERNAME = 'netlab'
$env:SPRING_DATASOURCE_PASSWORD = '<пароль>'
```

Сборка и запуск:

```powershell
.\mvnw.cmd -DskipTests install
.\mvnw.cmd -pl backend spring-boot:run
```

Либо через собранный jar:

```powershell
.\mvnw.cmd -DskipTests package
java -jar backend/target/netlab-backend-0.1.0-SNAPSHOT.jar
```

Backend слушает `http://localhost:8080`. При старте Flyway применяет миграции, Hibernate проверяет схему (`ddl-auto=validate`) и не изменяет её сам. Если БД недоступна, старт завершается ошибкой `Unable to obtain connection from database: Communications link failure`, а не работой в частичном режиме.

Проверка:

```powershell
curl.exe http://localhost:8080/api/health
# {"status":"UP","database":"UP"}
```

### 4. Frontend

```powershell
npm.cmd --prefix frontend install
npm.cmd --prefix frontend run dev
```

Откройте `http://localhost:5173`. Vite проксирует `/api` на `http://localhost:8080`, поэтому браузер работает в same-origin режиме и cookie сессии/CSRF сохраняются без CORS.

## API спринта 1

| Метод | Путь | Доступ | Назначение |
|---|---|---|---|
| `GET` | `/api/health` | публичный | Проверка доступности БД: `200 {status, database}` или `503` |
| `GET` | `/api/auth/csrf` | публичный | CSRF-токен и cookie `XSRF-TOKEN` (не HttpOnly) |
| `POST` | `/api/auth/register` | публичный + CSRF | Регистрация; `201`, без автоматического входа |
| `POST` | `/api/auth/login` | публичный + CSRF | Вход; создаёт новую сессию |
| `POST` | `/api/auth/logout` | сессия + CSRF | Выход; инвалидирует сессию, `204` |
| `GET` | `/api/auth/me` | сессия | Текущий пользователь `{id, username}` |
| `GET` | `/api/projects` | сессия | Проекты владельца, сортировка по `updated_at DESC` |
| `POST` | `/api/projects` | сессия + CSRF | Создать проект; `201`, `version = 0` |
| `GET` | `/api/projects/{id}` | сессия | Проект владельца |
| `PATCH` | `/api/projects/{id}` | сессия + CSRF | Изменить `name`/`description`; обязателен `expectedVersion` |
| `DELETE` | `/api/projects/{id}?expectedVersion=N` | сессия + CSRF | Удалить проект; `204` |

Ошибки возвращаются как `application/problem+json` с полями `type`, `title`, `status`, `detail`, `code`, `traceId`; для ошибок валидации добавляется `errors` по полям. Ответы не содержат стектрейсов, SQL, имён классов и секретов. Основные коды: `VALIDATION_FAILED`, `INVALID_REQUEST`, `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `CSRF_INVALID`, `USERNAME_TAKEN`, `PROJECT_NOT_FOUND`, `PROJECT_NAME_TAKEN`, `PROJECT_VERSION_CONFLICT`, `INTERNAL_ERROR`.

## Переменные окружения

| Переменная | Обязательна | Назначение |
|---|---|---|
| `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | для `compose.yml` | Инициализация контейнера MySQL; `MYSQL_USER`/`MYSQL_PASSWORD` создаёт пользователя приложения |
| `SPRING_DATASOURCE_URL` | да | JDBC URL базы `netlab` |
| `SPRING_DATASOURCE_USERNAME` | да | Пользователь БД (не `root`) |
| `SPRING_DATASOURCE_PASSWORD` | да | Пароль пользователя БД |
| `SERVER_PORT` | нет | Порт Backend, по умолчанию `8080` |
| `NETLAB_SESSION_COOKIE_SECURE` | нет | `true` при работе за HTTPS; по умолчанию `false` |
| `NETLAB_TEST_DB_URL` | нет | JDBC URL для интеграционных тестов; по умолчанию `127.0.0.1:3306/netlab_test` |
| `NETLAB_TEST_DB_USERNAME` | нет | Пользователь тестовой БД; по умолчанию `netlab` |
| `NETLAB_TEST_DB_PASSWORD` | для `-Pintegration` | Пароль пользователя тестовой БД (значения по умолчанию нет) |
| `NETLAB_AI_*` | нет | Зарезервированы на будущее, в спринте 1 не используются |

Пароли и ключи нельзя коммитить: `.env`, `.env.*` (кроме `.env.example`), ключи, `target/`, `node_modules/`, `dist/` и локальные данные исключены в `.gitignore`. Frontend не получает серверных секретов и не использует `VITE_*`-переменные с ключами.

## Тесты и сборка

```powershell
# 1. Модульные тесты Engine и Backend + unit-тесты Backend (MySQL не нужен)
.\mvnw.cmd test

# 2. Проверка изоляции зависимости Engine (не должно быть spring-*, jakarta.persistence, jackson-*, tomcat-*)
.\mvnw.cmd -pl simulation-engine dependency:tree

# 3. Интеграционные тесты Backend против MySQL (используется только схема netlab_test)
$env:NETLAB_TEST_DB_PASSWORD = '<пароль пользователя netlab>'
# При необходимости переопределите URL, например для локального MySQL на порту 3307:
# $env:NETLAB_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3307/netlab_test?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false'
.\mvnw.cmd -Pintegration verify

# 4. Тесты Frontend (реальный Backend не требуется, fetch замокан)
npm.cmd --prefix frontend run test -- --run

# 5. Проверка типов и production-сборка Frontend
npm.cmd --prefix frontend run build
```

`BackendApiIT` создаёт пользователей и проекты со случайными именами и не очищает схему, поэтому тесты можно запускать повторно. Схема `netlab` интеграционными тестами не затрагивается.

## Фактически проверенные результаты спринта 1

- `.\mvnw.cmd test`: 24 модульных теста Backend (6 `AuthServiceTest`, 5 `CredentialsPolicyTest`, 13 `ProjectServiceTest`) и 13 тестов `EngineLimitsTest` — успешно.
- `.\mvnw.cmd -Pintegration verify`: 6 сценариев `BackendApiIT` против MySQL 8.0.46 — успешно.
- `npm.cmd --prefix frontend run test -- --run`: 7 тестов в 3 файлах — успешно.
- `npm.cmd --prefix frontend run build`: TypeScript и Vite production-сборка без ошибок.
- Ручной сценарий в браузере через Vite proxy: регистрация → вход → создание проекта → переименование → обновление страницы → конфликт версий через устаревшую `expectedVersion` → вход вторым пользователем (список пуст) → удаление проекта → выход → повторный вход. Все шаги прошли.
- Отказ БД: при остановленном MySQL `/api/health` вернул `503 {"status":"DOWN","database":"DOWN"}`; защищённый `/api/projects` вернул `500 INTERNAL_ERROR` в Problem Details без SQL и стектрейсов; после запуска MySQL health восстановился до `UP`. Запуск Backend с недоступной БД завершился с кодом `1` и ошибкой подключения Flyway к БД.

### Ограничения проверки в текущем окружении

- **Docker в окружении отсутствует.** Команды `docker compose config/up/ps/restart` и сохранность Docker-тома не выполнялись. Вместо этого проверка проведена на локальном MySQL 8.0.46 (порт `3307`): миграция V1 применилась на пустой БД, повторные запуски Backend и интеграционные тесты прошли, `ddl-auto=validate` не выявил расхождений. Файлы `compose.yml` и `docker/mysql/init/01-create-test-db.sql` подготовлены, но требуют фактической проверки на машине с Docker.
- Сервер по умолчанию работает по HTTP; HTTPS и `Secure`-cookie включаются настройкой `NETLAB_SESSION_COOKIE_SECURE=true` при развёртывании за TLS-прокси.

## Документация

- [documentation/README.md](documentation/README.md) — обзор проектной документации и статус реализации.
- [documentation/01-requirements-analysis.md](documentation/01-requirements-analysis.md) — требования и принятые решения.
- [documentation/02-architecture.md](documentation/02-architecture.md) — архитектура системы.
- [documentation/03-simulation-engine.md](documentation/03-simulation-engine.md) — модель движка и лимиты.
- [documentation/04-repository-and-dependencies.md](documentation/04-repository-and-dependencies.md) — структура, зависимости, конфигурация и команды.
- [documentation/05-data-model.md](documentation/05-data-model.md) — модель данных MySQL.
- [documentation/06-sprint-01-plan.md](documentation/06-sprint-01-plan.md) — план спринта 1, чек-лист и сценарий приёмки.
