# Замеры телеметрии / Telemetry measurements

13.12.2026 · macOS arm64 · Corretto 21.0.13 · Node 22.23.2 · Playwright 1.66.0 · Chromium · WebSocket 127.0.0.1

В каждом сценарии открыты 1, 3 или 5 экземпляров панели со шкалами. Показания скорости меняются на единицу каждые 16 мс. Прогрев занимает секунду, выборка — три секунды. Исходная версия взята из коммита `7b1a1dc` с той же версией `performance.cjs`, что и для итоговых замеров. Инструкция для повторения находится в [CONTRIBUTING.md](../../CONTRIBUTING.md).

Each run uses one, three or five Twin gauges pages on the same host. The synthetic speed ramp changes every 16 ms. Each configuration has one second of warm-up and a single three-second sample. The baseline uses commit `7b1a1dc` with the same final benchmark script. See [CONTRIBUTING.md](../../CONTRIBUTING.md) to reproduce it.

| Режим / Mode | Панели / Clients | JSON/s | Ответы на клиента / Replies per client per second | JVM CPU ms/s | Скорость / Speed age ms p50 / p95 | Кадр / Frame interval ms p50 / p95 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Исходный / Baseline | 1 | 6231 | 6226 | 690 | 8 / 15 | 16.7 / 17.4 |
| Исходный / Baseline | 3 | 11979 | 3976 / 3994 / 4002 | 1595 | 8 / 15 | 16.7 / 17.3 |
| Исходный / Baseline | 5 | 12112 | 2427 / 2424 / 2430 / 2412 / 2413 | 1520 | 8 / 15 | 16.6 / 17.5 |
| 20 Hz | 1 | 20 | 20 | 76 | 55 / 63 | 16.7 / 17.3 |
| 20 Hz | 3 | 20 | 20 / 20 / 20 | 106 | 54 / 63 | 16.7 / 17.5 |
| 20 Hz | 5 | 20 | 20 / 20 / 20 / 20 / 20 | 70 | 54 / 62 | 16.7 / 17.5 |
| 30 Hz | 1 | 30 | 30 | 129 | 40 / 49 | 16.7 / 17.5 |
| 30 Hz | 3 | 30 | 30 / 30 / 30 | 120 | 43 / 55 | 16.7 / 17.4 |
| 30 Hz | 5 | 30 | 30 / 30 / 30 / 30 / 30 | 120 | 40 / 54 | 16.7 / 17.5 |
| 60 Hz | 1 | 60 | 60 | 164 | 21 / 31 | 16.8 / 17.5 |
| 60 Hz | 3 | 60 | 60 / 60 / 60 | 176 | 21 / 29 | 16.7 / 17.5 |
| 60 Hz | 5 | 60 | 60 / 60 / 60 / 60 / 60 | 152 | 22 / 38 | 16.7 / 17.4 |

При пяти клиентах в режиме 30 Гц процесс Java использовал примерно на 92% меньше процессорного времени, чем в исходном режиме без ограничения. Медианный возраст показания вырос с 8 до 40 мс. Интервал между кадрами остался близок к 16,7 мс.

CPU включает потоки тестовой JVM и сбор метрик. Значение выше 1000 мс/с возможно на нескольких ядрах. Возраст скорости оценивается по округлённым цифрам после вызова render, вдали от разворотов тестовой последовательности. Задержка физического экрана не измерялась. Эти результаты не предсказывают FPS в ETS2 или ATS, нагрузку плагина или задержки Wi-Fi.

With five clients at 30 Hz, Java CPU time dropped by about 92% against the uncapped baseline. Median speed age increased from 8 to 40 ms. Frame intervals stayed near 16.7 ms. CPU includes all test JVM threads and instrumentation, so it can exceed 1000 ms/s. Speed age is estimated from rounded DOM values immediately after rendering, away from ramp reversals. These figures exclude display latency and do not predict in-game FPS, plugin overhead or Wi-Fi latency.
