# DataFirewall-ignite

Приложение на Spring Boot с Apache Ignite Client для парсинга SQL в исполняемый Java байткод.
Байткод записывается в IgniteCache.

### IgniteCache
- **Аутентификация** - Подключение к Ignite Server по логину и паролю через тонкий клиент Ignite.
- **Кэш с проверками** - В кэш харнятся байткоды всех проверок, выгруженных из базы Postgres. Хранение в формате IgniteCache<String, byte[]>
- **Кэш с политиками** - В кэш хранятся политики применения проверок.

### Парсинг SQL
Парсинг SQL осуществляется с использованием ANTLR грамматики.

### Загрузка Java классов
Загрузка Java классов из byte[] осуществляется с использованием Janino.

### Запуск приложения
Запуск собранного jar выполняется по команде:
```bash
java \
  --add-opens=java.base/jdk.internal.access=ALL-UNNAMED \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED \
  --add-opens=java.base/sun.nio.ch=ALL-UNNAMED \
  --add-opens=java.base/sun.util.calendar=ALL-UNNAMED \
  --add-opens=java.management/com.sun.jmx.mbeanserver=ALL-UNNAMED \
  --add-opens=jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED \
  --add-opens=java.base/sun.reflect.generics.reflectiveObjects=ALL-UNNAMED \
  --add-opens=jdk.management/com.sun.management.internal=ALL-UNNAMED \
  --add-opens=java.base/java.io=ALL-UNNAMED \
  --add-opens=java.base/java.nio=ALL-UNNAMED \
  --add-opens=java.base/java.net=ALL-UNNAMED \
  --add-opens=java.base/java.util=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent.locks=ALL-UNNAMED \
  --add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED \
  --add-opens=java.base/java.lang=ALL-UNNAMED \
  --add-opens=java.base/java.lang.invoke=ALL-UNNAMED \
  --add-opens=java.base/java.math=ALL-UNNAMED \
  --add-opens=java.sql/java.sql=ALL-UNNAMED \
  --add-opens=java.base/java.lang.reflect=ALL-UNNAMED \
  --add-opens=java.base/java.time=ALL-UNNAMED \
  --add-opens=java.base/java.text=ALL-UNNAMED \
  --add-opens=java.management/sun.management=ALL-UNNAMED \
  --add-opens=java.desktop/java.awt.font=ALL-UNNAMED \
  -jar datafirewall-0.0.1-SNAPSHOT.jar
  ```

Для удобства запуска в корне проекта добавлен start.sh

### Примеры использования
Для использования добавлены контроллеры для парсинга и компиляции SQL -> java class и тестирования логики самих проверок.

- **/api/v1/test/compile/{serviceName}** - для парсинга и компиляции. По результатам выполнения в кэш складываются byte[] проверок, а в памяти сохраняются экземпляры классов проверок выгруженных через ClassLoader.

- **/api/v1/test/start** - запуск проверок. В теле запроса подается json с данными для проверки.

- **/api/v1/cache/refresh** - запуск обновления всего кэша.


### Kafka Producer
В application.yaml указать реквизиты для подключения к Kafka с TLS.
Для отладки можно выклчить Kafka в параметре spring.kafka.cache-update.enabled

### Actuator
Для healthcheck использовать endpoint-ы
```bash
  /actuator/health
  /actuator/health/liveness
  /actuator/health/readiness
  ```

### Обновление кэша
Кэши для комплированных проверок и для политик обновляются параллельно (CacheRefreshService).
Обновление запускается как по расписанию (application.yaml - sync раздел), так и по REST API.
Обновление потокобезопасно. Если запущено обновление по расписанию, то по REST API вернется 409 Conflict (уже обновляется). И наоборот, если запущено обновление по REST API, то следующий запуск по расписанию не начнется, пока не завершится ранее запущенное обновление.
Timeout настраивается из application.yaml и является серверным, т.е. при превышении принудительно на сервере принудительно завершается выполнение обновления. Принудительное завершение также безопасно в виду ведения версионности. Если кэш начал обновляться, но при этом не завершил обновление, то при следующем запуске будет создана новая полная версия.

### Расписание обновления кэша
По умолчанию включение обновления по расписанию задается через application.yaml.
В процессе работы приложения можно включить/выключить обновление по расписанию через PUT /cache/scheduled/enable или disable.

### Универсальные справочники в тексте проверок
В SQL-тексте проверки (datafirewall.dqchecks.sql_query) можно использовать значения
универсальных справочников. Значения подставляются (инлайнятся) в текст проверки при
компиляции правила, поэтому байткод остаётся автономным и рантайм Flink не меняется.

Таблицы (миграция V2__create_rule_dictionaries.sql):
- **datafirewall.rule_dictionaries** — справочник (code, name, is_active)
- **datafirewall.rule_dictionary_items** — элементы (dictionary_code, item_key, item_value, is_active)

  Макросы в SQL проверки:
- `dict_values('CODE')` — список всех активных item_value справочника, для IN/NOT IN:
  ```sql
  "doc_type" IN (dict_values('ALLOWED_DOC_TYPES'))
  "region" NOT IN (dict_values('BLOCKED_REGIONS'))
  ```
- `dict_value('CODE','KEY')` — одно активное значение по item_key:
  ```sql
  "age_days" <= dict_value('LIMITS','MAX_AGE')
  ```
  
  Семантика:
- пустой (или состоящий только из неактивных элементов) справочник разворачивается в `NULL`:
  `IN (NULL)` — всегда ложь, `NOT IN (NULL)` — всегда ложь;
- имена справочников и ключи регистрозависимы (как хранятся в БД);
- значения подставляются как строковые литералы, одинарные кавычки экранируются `''`;
- порядок значений детерминированный (ORDER BY item_value) — важен для хэша правила;
- хэш правила считается по тексту с развёрнутыми макросами: изменение значений
  справочника автоматически перекомпилирует правило на ближайшем refresh;
- если справочник или элемент не найден/неактивен, правило не компилируется,
  причина попадает в lastCompilationErrors (ответ /api/v1/cache/refresh и лог),
  предыдущий байткод правила сохраняется, следующая попытка — на ближайшем refresh.