# NotPulse · Privacy / Конфиденциальность

Applies to NotPulse and NotPulse Lite 2.50.0. Older versions can have different sharing and update behavior. This document describes the client and the connected services the client uses. It does not cover the Minecraft server you join or unrelated mods.

## Выбор игрока

**Обмен CPS выключен по умолчанию.** Отказ не мешает играть. В основной версии нажмите End → Сервер, измените переключатель и сохраните. В Lite нажмите End и выберите включение или отключение. Клавиша K меняет только видимость чужих цифр. Настройки старого обязательного обмена не включают отправку в этой версии.

При включённом обмене в сетевой игре, включая совместную локальную игру, NotPulse отправляет на cps.shimsk.ru UUID, CPS, пик и размер окна, метку ритма. При срабатывании могут передаваться сводные показатели интервалов и удержаний. Сервис видит адрес соединения. Другие пользователи сервиса видят CPS и метку у ника. При отключении прекращаются новые запросы. Уже переданные записи остаются у оператора. В серверном коде стандартное хранение истории CPS составляет 7 дней с периодической очисткой. Действующие настройки, сроки хранения журналов и резервных копий могут отличаться.

**PHL подключается отдельно.** Выйдите из лиги через профиль, чтобы остановить обмен с ней. Закрытие меню и выключение CPS этого не делают. Профиль, составы, действия и результаты матчей, покупки, ставки, подписи, сведения о клюшках и загруженные материалы хранятся до очистки администратором. Участникам лиги видны история изменений составов, результаты карьеры, рейтинг игрока и командный прогноз по завершённым матчам. Личный ключ профиля хранится в config/notpulse. Не отправляйте его другим людям. Локальная тепловая карта и мгновенные повторы не требуют загрузки видео на сервер. Архив записи матча может содержать UUID и CPS.

Судейское табло передаёт время и удаления на phlstreams.hobenboben.online. Дополнительные виджеты используют Open-Meteo для поиска города и погоды, Coinbase для курса BTC. Голосовые сигналы слышны в радиусе Simple Voice Chat при включённой передаче. Подробности ниже.

По вопросам доступа и удаления обратитесь к администратору PHL через личный канал лиги. Для технических вопросов можно открыть [задачу GitHub](https://github.com/llebedev/NotPulse/issues). Задачи публичны. Не публикуйте там ключи, IP, UUID, коды доступа или файлы конфигурации.

## English

**Controls.** Both clients start with CPS sharing off. In the full client, use End → Server → CPS sharing and save. In Lite press End and choose enable or disable. K changes the local display only. Disabling sharing stops new CPS reports and clears the local peer list. It does not retract reports already sent. You can play multiplayer without sharing.

**Click exchange.** In multiplayer, including shared LAN worlds, enabling sharing connects to https://cps.shimsk.ru/v1/pulse. Reports typically run every 200 ms when connected. They include UUID, CPS, peak/window values and a rhythm flag. Alerts can include summary statistics about timing, repeated intervals and holds. The CPS report excludes raw click events, chat, inventory and the Minecraft server address. The service and network operators can see connection addresses. Data is linked to UUIDs. Other connected players can see your CPS and warning by your name. The flag is not conclusive evidence of automation. Reference server settings retain CPS history for seven days with periodic cleanup. Live configuration, backups and infrastructure logs may differ.

**Optional league.** Joining PHL enables authenticated requests to cps.shimsk.ru for your UUID, name, profile credential, membership, match state and actions. Other data can include roles, rosters, rink center and orientation, spray placement, registered stick identifiers, cosmetic settings, autographs, standings, votes, tips, coin balances, predictions and transactions. Shared records include roster change history, career results, role ratings and team forecasts based on completed matches. Other users can view shared records and download team artwork and sounds. League records can persist until administrative cleanup. Leaving PHL stops league polling. Closing its menu or disabling CPS does not. Protect the local profile files in config/notpulse. Roster names can be entered by officials even for players without this client.

**Other services.** The active match referee sends clock state and up to four penalties with event identifiers to https://phlstreams.hobenboben.online/api/clock. Optional Simple Voice Chat transmission sends selected referee signals to nearby listeners. Weather uses geocoding-api.open-meteo.com for city queries and api.open-meteo.com for selected coordinates. The optional BTC widget requests the selected currency from api.coinbase.com. Each provider sees connection metadata and sets its own retention practices.

**Local data.** Settings, selected locations, profile credentials, exports and caches are stored on your device. Ice heatmaps are calculated locally. Instant replay frames are held in memory. Recorded replay archives can contain UUIDs, CPS and warning flags. Anyone receiving those files can read the included data. This version does not install updates, connect to Android or control a phone.

**Requests.** Contact the PHL administrator privately for access, correction or deletion of hosted records. For technical questions, use [GitHub Issues](https://github.com/llebedev/NotPulse/issues). Issues are public. Keep personal information, keys and credentials private.
