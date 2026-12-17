# 05. Модель данных MySQL

## 1. Общие принципы

- СУБД: MySQL 8.4 LTS, InnoDB, кодировка `utf8mb4`.
- Все временные метки — в UTC (`DATETIME(6)`); драйвер и Hibernate настроены на UTC.
- Идентификаторы — `BIGINT AUTO_INCREMENT`; клиент не назначает идентификаторы сущностей.
- Схема изменяется **только** миграциями Flyway. Hibernate работает с `ddl-auto=validate` и не создаёт/не изменяет таблицы.
- В БД хранится постоянная конфигурация и результаты обучения. Runtime симуляции (ARP-таблицы, MAC-таблицы, пакеты, очередь событий, трассы) в БД не сохраняется.
- Формат IPv4 и MAC проверяется в Backend и повторно в движке; СУБД отвечает за ссылочную целостность, уникальность и диапазоны, которые можно выразить ограничениями.

## 2. ER-диаграмма

```mermaid
erDiagram
    USERS ||--o{ PROJECTS : owns
    PROJECTS ||--o{ DEVICES : contains
    DEVICES ||--|| NETWORK_CONFIGURATIONS : has
    NETWORK_CONFIGURATIONS ||--o{ NETWORK_INTERFACES : defines
    NETWORK_CONFIGURATIONS ||--o{ STATIC_ROUTES : defines
    NETWORK_INTERFACES ||--o| NETWORK_CONNECTIONS : endpoint_a
    NETWORK_INTERFACES ||--o| NETWORK_CONNECTIONS : endpoint_b
    USERS ||--o{ LABORATORY_RESULTS : receives
    LABORATORIES ||--o{ LABORATORY_RESULTS : checked_in
    PROJECTS |o--o{ LABORATORY_RESULTS : context
```

## 3. Таблицы

### 3.1. `users`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `username` | VARCHAR(50) | NOT NULL, UNIQUE | Логин; нормализуется (trim, нижний регистр) |
| `password_hash` | VARCHAR(100) | NOT NULL | BCrypt-хэш, никогда не возвращается в API |
| `enabled` | BOOLEAN | NOT NULL DEFAULT TRUE | Блокировка учётной записи |
| `created_at` | DATETIME(6) | NOT NULL | Время регистрации |

Пароль в открытом виде не хранится и не логируется. Email, роли и аватар в версии 1 не нужны.

### 3.2. `projects`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `owner_id` | BIGINT | NOT NULL, FK → `users(id)` ON DELETE CASCADE | Владелец |
| `name` | VARCHAR(120) | NOT NULL | Название |
| `description` | VARCHAR(1000) | NULL | Описание |
| `version` | BIGINT | NOT NULL DEFAULT 0 | Версия для оптимистической блокировки |
| `created_at` | DATETIME(6) | NOT NULL | Создание |
| `updated_at` | DATETIME(6) | NOT NULL | Последнее изменение |

Ограничения и индексы:

- `UNIQUE (owner_id, name)` — у одного пользователя нет двух проектов с одинаковым названием.
- `INDEX (owner_id)` — список проектов пользователя.

`version` увеличивается при каждой изменяющей операции над проектом или его топологией. Изменение выполняется условным обновлением (`WHERE id = ? AND owner_id = ? AND version = ?`); если строка не обновлена, возвращается `409 Conflict` или `404 Not Found` без раскрытия чужих проектов.

### 3.3. `devices`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `project_id` | BIGINT | NOT NULL, FK → `projects(id)` ON DELETE CASCADE | Проект |
| `type` | VARCHAR(16) | NOT NULL, CHECK IN (`COMPUTER`, `SWITCH`, `ROUTER`, `SERVER`) | Тип |
| `name` | VARCHAR(64) | NOT NULL | Отображаемое имя |
| `pos_x` | DOUBLE | NOT NULL | Координата на холсте |
| `pos_y` | DOUBLE | NOT NULL | Координата на холсте |
| `created_at` | DATETIME(6) | NOT NULL | Создание |
| `updated_at` | DATETIME(6) | NOT NULL | Изменение |

Ограничения:

- `UNIQUE (project_id, name)`.
- `INDEX (project_id)`.
- Координаты — только для редактора; движок их не получает.

### 3.4. `network_configurations`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `device_id` | BIGINT | NOT NULL, UNIQUE, FK → `devices(id)` ON DELETE CASCADE | Устройство |
| `updated_at` | DATETIME(6) | NOT NULL | Последнее изменение конфигурации |

Это корень агрегата конфигурации: интерфейсы и статические маршруты принадлежат ему. Один к одному с устройством. Отдельная таблица выбрана как точка расширения для будущих общих параметров IP-стека (например, TTL по умолчанию), а не только как формальное соблюдение списка сущностей.

### 3.5. `network_interfaces`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `network_configuration_id` | BIGINT | NOT NULL, FK → `network_configurations(id)` ON DELETE CASCADE | Конфигурация |
| `name` | VARCHAR(16) | NOT NULL | `eth0`, `eth1`, … |
| `mac_address` | CHAR(17) | NOT NULL, UNIQUE | MAC в верхнем регистре `AA:BB:CC:DD:EE:FF` |
| `admin_up` | BOOLEAN | NOT NULL DEFAULT TRUE | Административное состояние |
| `ip_address` | VARCHAR(15) | NULL | IPv4 в канонической записи |
| `prefix_length` | TINYINT UNSIGNED | NULL | Длина префикса 0…32 |

Ограничения:

- `UNIQUE (network_configuration_id, name)`.
- `UNIQUE (mac_address)` — MAC уникален в пределах инсталляции; при будущем клонировании проекта конфликтующие адреса перегенерируются.
- `CHECK (prefix_length IS NULL OR prefix_length BETWEEN 0 AND 32)`.
- `CHECK ((ip_address IS NULL AND prefix_length IS NULL) OR (ip_address IS NOT NULL AND prefix_length IS NOT NULL))`.
- `INDEX (network_configuration_id)`.

Правила приложения:

- Интерфейс Switch не может иметь IPv4.
- Набор интерфейсов создаётся вместе с устройством (1/4/8 согласно типу) и в версии 1 не расширяется через UI.
- Формат IPv4 и корректность адреса сети проверяются в Backend и движке.

### 3.6. `static_routes`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `network_configuration_id` | BIGINT | NOT NULL, FK → `network_configurations(id)` ON DELETE CASCADE | Конфигурация |
| `destination_prefix` | VARCHAR(15) | NOT NULL | Адрес сети назначения (канонический) |
| `prefix_length` | TINYINT UNSIGNED | NOT NULL | Длина префикса 0…32 |
| `next_hop` | VARCHAR(15) | NOT NULL | IPv4 следующего узла |

Ограничения:

- `UNIQUE (network_configuration_id, destination_prefix, prefix_length)` — одинаковый префикс назначения на одном устройстве неоднозначен и запрещён.
- `CHECK (prefix_length BETWEEN 0 AND 32)`.
- `INDEX (network_configuration_id)`.

Маршрут по умолчанию — строка `0.0.0.0/0`. Connected-маршруты не хранятся: они выводятся движком из включённых интерфейсов с IPv4. Next hop может быть недостижим по connected-сети — это допустимая учебная ошибка; маршрут сохраняется, но движок считает его неактивным.

### 3.7. `network_connections`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `interface_a_id` | BIGINT | NOT NULL, UNIQUE, FK → `network_interfaces(id)` ON DELETE RESTRICT | Первый конец кабеля |
| `interface_b_id` | BIGINT | NOT NULL, UNIQUE, FK → `network_interfaces(id)` ON DELETE RESTRICT | Второй конец кабеля |
| `delay_ms` | INT | NOT NULL DEFAULT 10 | Задержка распространения, 0…60 000 мс |
| `created_at` | DATETIME(6) | NOT NULL | Создание |

Ограничения:

- `CHECK (interface_a_id < interface_b_id)` — канонический порядок концов; исключает дублирование «A→B» и «B→A».
- `CHECK (delay_ms BETWEEN 0 AND 60000)`.
- Два `UNIQUE` на концах означают: интерфейс участвует не более чем в одном кабеле.
- `project_id` намеренно не хранится: проект выводится через цепочку `interface → configuration → device → project`, что исключает рассогласование денормализованного поля. Приложение проверяет, что оба конца принадлежат устройствам одного проекта и разным устройствам.

### 3.8. `laboratories`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `slug` | VARCHAR(64) | NOT NULL, UNIQUE | Стабильный идентификатор в URL |
| `title` | VARCHAR(150) | NOT NULL | Название |
| `summary` | VARCHAR(1000) | NOT NULL | Краткое описание |
| `difficulty` | VARCHAR(16) | NOT NULL, CHECK IN (`EASY`, `MEDIUM`, `HARD`) | Сложность |
| `definition_json` | JSON | NOT NULL | Условие, начальная топология, список проверок и их параметры |
| `version` | INT | NOT NULL DEFAULT 1 | Версия содержимого |
| `published` | BOOLEAN | NOT NULL DEFAULT FALSE | Доступность студентам |
| `created_at` | DATETIME(6) | NOT NULL | Создание |
| `updated_at` | DATETIME(6) | NOT NULL | Изменение |

`definition_json` содержит только данные, а не исполняемый код. Типы проверок реализованы в `learning` и перечислены в коде; миграция не может добавить произвольный скрипт. Опубликованные лабораторные изменяются новой миграцией с увеличением `version`; жёсткое удаление используется только если на лабораторную ещё нет результатов.

### 3.9. `laboratory_results`

| Колонка | Тип | Ограничения | Назначение |
|---|---|---|---|
| `id` | BIGINT | PK, AUTO_INCREMENT | Идентификатор |
| `user_id` | BIGINT | NOT NULL, FK → `users(id)` ON DELETE CASCADE | Студент |
| `laboratory_id` | BIGINT | NOT NULL, FK → `laboratories(id)` ON DELETE RESTRICT | Лабораторная |
| `project_id` | BIGINT | NULL, FK → `projects(id)` ON DELETE SET NULL | Проверенный проект (может быть удалён позже) |
| `attempt_number` | INT | NOT NULL | Номер попытки |
| `status` | VARCHAR(16) | NOT NULL, CHECK IN (`PASSED`, `FAILED`) | Итог |
| `score` | TINYINT UNSIGNED | NOT NULL, CHECK 0…100 | Доля выполненных проверок, % |
| `details_json` | JSON | NOT NULL | Результаты каждой проверки и фактическая трассировка-доказательство |
| `created_at` | DATETIME(6) | NOT NULL | Время завершения проверки |

Ограничения:

- `UNIQUE (user_id, laboratory_id, attempt_number)`.
- `INDEX (user_id, laboratory_id, created_at)`.
- `INDEX (project_id)`.
- `status = PASSED` выставляется только если все обязательные проверки прошли; ИИ не изменяет эту строку.

## 4. Политика удаления и целостность

| Операция | Что происходит |
|---|---|
| Удаление проекта | Сервис в одной транзакции: удаляет все `network_connections`, концы которых принадлежат устройствам проекта; удаляет проект. Каскадно удаляются устройства → конфигурации → интерфейсы/маршруты. У результатов лабораторных `project_id` становится `NULL` |
| Удаление устройства | Сервис удаляет кабели, подключённые к его интерфейсам, затем устройство; конфигурация, интерфейсы и маршруты удаляются каскадно |
| Удаление соединения | Удаляется только строка соединения; устройства и конфигурации не меняются |
| Удаление интерфейса | В версии 1 интерфейсы не удаляются по одному. Если интерфейс подключён кабелем, FK `RESTRICT` не даст удалить его в обход сервиса |
| Удаление пользователя | В версии 1 отдельного сценария нет. При появлении: проекты и результаты удаляются каскадно, предварительно очищаются соединения |
| Удаление лабораторной | Запрещено при наличии результатов (`RESTRICT`); вместо этого `published = FALSE` |

Почему для соединений выбран `ON DELETE RESTRICT`: БД не должна допустить кабель, ссылающийся на несуществующий порт. Явное удаление кабелей в сервисе делает порядок действий понятным и тестируемым.

## 5. Пример ключевых ограничений (SQL-эскиз)

Это не готовая миграция, а иллюстрация решений, которые будут перенесены в Flyway:

```sql
CREATE TABLE network_connections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    interface_a_id BIGINT NOT NULL,
    interface_b_id BIGINT NOT NULL,
    delay_ms INT NOT NULL DEFAULT 10,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_connection_a (interface_a_id),
    UNIQUE KEY uk_connection_b (interface_b_id),
    CONSTRAINT fk_connection_a FOREIGN KEY (interface_a_id)
        REFERENCES network_interfaces (id) ON DELETE RESTRICT,
    CONSTRAINT fk_connection_b FOREIGN KEY (interface_b_id)
        REFERENCES network_interfaces (id) ON DELETE RESTRICT,
    CONSTRAINT chk_connection_order CHECK (interface_a_id < interface_b_id),
    CONSTRAINT chk_connection_delay CHECK (delay_ms BETWEEN 0 AND 60000)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
```

## 6. Версионирование схемы

| Миграция | Содержание | Этап |
|---|---|---|
| `V1__users_and_projects.sql` | `users`, `projects` | Спринт 1 |
| `V2__topology.sql` | `devices`, `network_configurations`, `network_interfaces`, `static_routes`, `network_connections` | Этапы 2–3 |
| `V3__laboratories.sql` | `laboratories`, `laboratory_results` | Этап 9 |
| Последующие `V...` | Изменения и версии контента | По мере необходимости |

Правила:

- Применённая миграция не редактируется; исправление оформляется следующей миграцией.
- На чистой схеме все миграции применяются без ручных действий.
- Схема `netlab_test` создаётся тем же набором миграций.
- После применения миграций стартует контекст с `hibernate.ddl-auto=validate`: расхождение между сущностями и схемой обнаруживается сразу.

## 7. Что не хранится в БД

- Очередь событий, виртуальное время, ARP- и MAC-таблицы.
- Пакеты и кадры в полёте, состояния диагностических операций.
- Строки терминала и журнал трассировки (живут в UI/сессии).
- Ключи и настройки ИИ-провайдера в виде данных предметной области.
- Пароли в открытом виде и CSRF-токены.
