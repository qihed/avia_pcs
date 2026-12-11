# КР №4 — Android-клиент авиабронирования

Исходная система: `https://github.com/qihed/avia_pcs`, ветка `main` (состояние на 11.12.2026).
Android-база адаптирована из `android-client` примера Student Hub преподавателя.

## В комплекте

- `android-client/`: Java 17, Android Gradle Plugin 8.13.2, Retrofit/OkHttp, Android Keystore.
- Рабочие экраны: вход, смена пароля, восстановление сессии, ролевое меню, бронирования (чтение, поиск, архив и серверная пагинация), статистика.
- В статистике `GET /api/analytics` отображаются шесть KPI и группировки по статусу и классу. Для требований КР №4 добавлен дополнительный endpoint `GET /api/analytics/mobile`.
- Заглушки-экраны для других участников: справочники, массовые операции/CSV, пользователи и аудит. **Это не готовая реализация этих разделов.**
- `backend/src/main/java/ru/mirea/avia/controller/MobileAnalyticsController.java`: новый read-only endpoint, без изменения существующих backend-файлов.
- Три набора JUnit unit-тестов на проверку пароля, форматирование аналитики и рейсов.

## Интеграция в командный репозиторий (без перезаписи файлов)

В корне свежего репозитория `avia_pcs` скопируйте **два элемента** из архива:

1. Каталог `android-client/` целиком в корень репозитория.
2. Файл `backend/src/main/java/ru/mirea/avia/controller/MobileAnalyticsController.java` в одноимённый путь.

Если в `main` уже появился `android-client`, **не заменяйте его целиком**: сначала сравните изменения.

Рекомендуемый Git-процесс:

```bash
cd ~/IdeaProjects/avia_pcs
git fetch origin
git switch main
git pull --ff-only origin main
git switch -c katya/android-kr4-analytics
# затем скопируйте android-client и MobileAnalyticsController.java из архива
git status --short
git add android-client backend/src/main/java/ru/mirea/avia/controller/MobileAnalyticsController.java
git commit -m "feat(android): add Avia PCS mobile foundation and analytics"
git push -u origin katya/android-kr4-analytics
```

Создайте PR из ветки `katya/android-kr4-analytics` в `main`; не сливайте без командного ревью.

## Запуск

1. Из корня `avia_pcs` запустите backend/PostgreSQL через Docker по основному README.
2. Проверьте `http://localhost:8080/actuator/health` и эндпоинты после авторизации.
3. Откройте **папку `android-client`** в Android Studio. Используйте JDK 17 для Gradle и установите Android SDK 37.
4. Gradle Sync, затем запустите Android Emulator (API 26+).
5. Debug API: `http://10.0.2.2:8080/api/` (`AVIA_DEBUG_API_URL` в Gradle при необходимости).
6. Войдите под существующим логином и паролем из **вашей** БД. Пароли в файлах проекта не прописаны.
7. Перейдите в «Аналитика». Дополнительные поля появятся после добавления server endpoint из архива и перезапуска backend.

Для физического устройства используйте `adb reverse tcp:8080 tcp:8080`, а адрес адаптируйте отдельно.
Release конфигурация требует HTTPS. Не используйте `http://10.0.2.2` в release.

## API и безопасность

- `POST /api/auth/login` с `{login,password,clientType:"NATIVE"}`. Текущий Spring Boot DTO принимает `login/password` и игнорирует дополнительное поле `clientType`, если Jackson не настроен на запрет неизвестных полей; серверный код менять не нужно для получения JSON refresh-токена. При будущем изменении backend синхронизировать контракт.
- `POST /api/auth/refresh`, `/logout`, `/change-password`, `GET /api/auth/me` — по реальным контрактам backend.
- Access JWT хранится только в памяти, refresh токен — AES/GCM через Android Keystore.
- Correlation ID добавляется ко всем запросам через OkHttp interceptor, Bearer JWT — к защищенным.
- После 401 Authenticator синхронизирует refresh; retry только один раз.
- Пароли и JWT в Logcat не пишутся; прямого подключения к PostgreSQL нет.
- Роли актуального backend: `MODERATOR`, `ADMIN` (а не `VIEWER/EDITOR` из ранней версии).

## Что ещё должна сделать команда по ТЗ

- Реализовать экраны карточки, создания/изменения бронирования с `version` и обработкой 409.
- Справочники рейсов и пассажиров: CRUD в пределах прав.
- Заметки с закреплением, управление тегами, массовые действия с обработкой частичных ошибок.
- Импорт CSV через системный file picker, multipart/form-data, preview, confirm, export в файл. Текущий backend `/api/bookings/management/csv/preview` и `/apply` принимает JSON-строку CSV, поэтому **multipart-загрузка пока несовместима с ТЗ** и требует серверного расширения.
- Управление пользователями, журнал аудита с поиском и проверкой ADMIN.
- Проверить сценарии защиты с двумя ролями и представить функциональность на эмуляторе.

## Проверки и ограничения

Проект сгенерирован по реальным исходным backend DTO и endpoint-ам GitHub, но **Gradle Sync / сборка APK / тесты на эмуляторе в этом окружении не выполнялись** (нет Android SDK и Gradle distribution). После импортирования в Android Studio обязательно выполнить `./gradlew testDebugUnitTest assembleDebug` и устранить обнаруженные несовместимости, если команда обновит API.

Это подготовленная база для командной разработки и рабочий исходный код аналитики, **не завершённая КР №4 целиком**.
