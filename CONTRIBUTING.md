# Как внести изменения / Contributing

## Русский

Сообщайте об ошибках и предлагайте функции через Issues. Для исправления создайте ветку, запустите `mvnw.cmd test` и откройте pull request в `main`. Укажите номер задачи, например `Closes #123`. Для изменений интерфейса проверьте русский и английский языки с `--dados-teste` и приложите снимки экрана без личных данных.

Для проверок браузера выполните из корня проекта следующие команды. В Windows замените `sh ./mvnw` на `.\mvnw.cmd`.

```sh
npm ci --prefix tools/web-test
npm --prefix tools/web-test run browser
node tools/web-test/panels.cjs
sh ./mvnw -Dbrowser=transport test
sh ./mvnw -Dtest=BrowserServerTest -Dbrowser=performance -Dhz=30 test
```

Первый сценарий подменяет HTTP и отключает WebSocket. Второй проверяет восстановление локального WebSocket и лимиты. Последний создаёт 1, 3 и 5 клиентов, прогревает их одну секунду и измеряет три секунды. Повторите с `-Dhz=20` и `-Dhz=60`. Метрики и ограничения описаны в [отчёте](tools/web-test/MEASUREMENTS.md).

## English

Use Issues for bug reports and suggestions. Work on a branch, run `mvnw.cmd test` and open a pull request against `main`. Link the issue with `Closes #123`. For UI changes, test Russian and English with `--dados-teste` and include screenshots without personal information.

Run the commands above from the project root. On Windows use `.\mvnw.cmd` in place of `sh ./mvnw`. The first browser suite uses mocked HTTP. The transport suite checks reconnection and live rate limits over a local WebSocket. The optional benchmark uses 1, 3 and 5 clients with one second of warm-up and three seconds of sampling. Repeat with `-Dhz=20` and `-Dhz=60`. See [measurements](tools/web-test/MEASUREMENTS.md) for limitations.
