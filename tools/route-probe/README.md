# Route Advisor • Проверка базовой карты ETS2

1. Распакуйте весь ZIP в доступную для записи папку на Windows x64. Сохраните все файлы рядом. Устанавливать Node.js или запускать игру не требуется.
2. Запустите RouteProbe.cmd. Если Steam использует другую библиотеку, перетащите папку Euro Truck Simulator 2 или её base_map.scs на RouteProbe.cmd. Используйте файлы на месте установки игры. Для расчёта пути рядом с base_map.scs должны находиться def.scs, base.scs и base_share.scs.
3. Откройте новую папку check-… рядом со сценарием. Для проверки пришлите только report.json, в том числе при ошибке. Если программа не запустилась, сообщите текст ошибки без личных путей.

DECODED означает, что декодер прочитал сектора и нашёл связи по идентификаторам. PARTIAL означает неполные данные. FAILED означает, что диагностика не смогла извлечь связанную выборку. VERSION указывает на неизвестный формат сектора, COMPRESSION — на неподдерживаемое сжатие. Поддерживаются несолёный HashFS v2 и сектора 907.

В версии 3 отдельно проверьте поле routing.status. SAMPLE_FOUND означает, что найден пробный путь между узлами двух компаний из разных городов. NO_SAMPLE означает, что среди проверенных пар такой путь не найден. Оба результата полезны. Поля assets и graph показывают покрытие определениями полос и развязок. DECODED относится только к чтению секторов.

Пробный путь отмечен зелёным. Он использует ориентировочные скорости по типу полос, без паромов, дорожных ограничений и проверки точного въезда на склад. worldMetres измеряет длину в координатах карты до пересчёта в игровые километры.

Схема overview.local.svg соединяет концы видимых базовых дорог прямыми линиями. Оранжевые точки обозначают компании. Линии не показывают кривизну, проезды внутри развязок и разрешённые направления. Положение склада не гарантирует точность въезда. Это проверка извлечения, точность маршрутизации предстоит проверить отдельно.

Оставьте network.local.json и overview.local.svg на своём ПК. Утилита ничего не отправляет и открывает архив только для чтения.

# Route Advisor • ETS2 base map check

Extract the entire ZIP into a writable Windows x64 folder. Run RouteProbe.cmd or drop the installed ETS2 folder or its original base_map.scs onto the script. For English output use RouteProbe.cmd "path to game" --en. No Node installation or running game is required.

Send only report.json from the new check-… folder, even on failure. Keep the network and SVG files local. DECODED indicates successful decoding and ID matching, PARTIAL indicates incomplete data, FAILED indicates no usable sample. VERSION means an unsupported sector version. The probe targets unsalted HashFS v2 and sector 907. The offline overview shows straight road chords and orange company markers. It does not validate junction geometry, entrances or directions. The archive is opened read-only.


Keep base_map.scs alongside def.scs, base.scs and base_share.scs in the original installation. In version 3 check routing.status separately. SAMPLE_FOUND indicates a test path between company access nodes in different cities, drawn in green. NO_SAMPLE means no path was found for the tested pairs. DECODED only describes the sector import. The path uses estimated speeds and excludes ferries. Restrictions, entrances and travel times are unverified. worldMetres is unscaled map distance.
