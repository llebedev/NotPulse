# NotPulse

A client-side ice hockey mod for Minecraft Java 26.3 on Fabric. Follow a match, customize your stick and check your click rate. The rink is part of your world. The mod does not build an arena or replace Minecraft server physics.

[Privacy / Конфиденциальность](PRIVACY.md) · [Sound sources](AUDIO.md) · [License](LICENSE)

## Getting started

Install Java 25, Fabric Loader 0.19.5 or later and Fabric API for Minecraft 26.3 (tested with 0.169.0+26.3). Copy **one** NotPulse client JAR to your profile’s mods folder. Remove previous NotPulse or Pulse CPS JARs. Install future versions manually. This client contains no self-updater or phone integration.

| Key | Full client |
| --- | --- |
| Home | Open PHL. Select Stick to customize a stone sword. League registration is optional. |
| End | HUD settings. Open Server, enable CPS sharing and save if you want to exchange click rates. |
| K | Toggle other players’ CPS numbers locally. This does not change your sharing preference. |
| I | Start or exit the cinematic puck camera. |
| J | Toggle the boat outline. Check your server’s rules before enabling visual aids. |
| V | Inspect your stick. |
| Z / M | Tip a player or reply to a tip during a PHL match. |
| N | Skip a goal replay. |

**Lite** only provides the CPS display and related controls. Press End to choose whether to exchange CPS and K to hide or show other players’ numbers. Both editions start with CPS sharing disabled, including when migrating from builds that required sharing. You can play multiplayer without it. A rhythm warning may be wrong and does not establish cheating.

PHL uses a shared service at cps.shimsk.ru. Referees control the clock and record goals. Scorekeepers assign scorers. Team artwork, audio, tips, player profiles, votes, the item market, cosmetic cases and spectator predictions use the league service. Coins are in-game units. No Minecraft server plugin is required for the PHL interface. Mod Menu, Flashback and Simple Voice Chat are optional integrations.

## Player cards and ice effects

Open PHL with **Home**. Open **Profile → Career** or select a player from the standings. Use **Account** for your balance, tag and referee controls. **Matches** lists your recent games. Cards show career results, the longest winning streak, MVP awards after voting closes and documented roster changes. A dash means the date or rating is unavailable. The portrait uses the live skin when available and a default head otherwise. Card finishes depend on OVR. Bronze covers 50–69, Silver 70–79, Gold 80–93 and Elite 94–99. Ice is for unrated players. The standings show the same ratings and still sort by role stats.

* **OVR** is a role-based score capped at 99. For skaters the primary total is goals for attackers or assists for playmakers. The other total has 55% weight. The formula is `round(50 + 49 × (1 − exp(−weightedTotal / 22)))`. Goalies use save share with a prior of 15 saves in 20 shots and the recorded goals-against average. Save share carries 72% weight. This is a career indicator and rewards match volume.
* **Teams → Compare** shows club logos, player cards, role-based OVR, Elo and head-to-head wins. Click a card for the full profile. Arrows below the cards page through the roster. All pages contribute to the estimate. A match with a submitted lineup uses that snapshot on both the comparison and spectator prediction screens. Otherwise the service uses the saved club rosters. Coin stakes have no effect.
* **Win estimate.** Team Elo starts at 1500 with K = 32 and uses completed games under the same team names. The baseline shrinks toward 50% until both teams have played five games. Each point of difference between the two average OVR ratings is worth eight Elo points, capped at ±180 before an adjustment for coverage. The service multiplies this adjustment by the smaller of the two ratios of rated players to roster size, using a minimum denominator of three. It applies the result to the baseline on the Elo scale. Unrated players do not count as zero. When either side has no ratings the estimate uses only team results. These are heuristic estimates, not calibrated odds.
* **Stick** offers five tape patterns. Save the design before applying it to a numbered stick. The tape stays with the item when traded. **Puck trail** and **Ice effects** are local display options. They do not change game mechanics.

## Cinematic camera

Set the center in Ice map or use the current match’s rink. Stand near the rink, press **I** and move the mouse to adjust the shot. Press **I** again to return. The camera follows an unoccupied, visible boat on the 53 × 29 rink. It varies height and angle, tests paths against block collisions and considers players blocking the shot. It moves the local viewpoint without moving the player. It can lose the puck behind obstructions.

Outside vanilla spectator mode, the camera is also available from the stands. Active roster players cannot use it outside spectator mode during their match. In non-spectator mode the camera rejects low viewpoints inside the rink. You must stay within 68 blocks of the center in the correct dimension. The camera checks the match and rink and stops if they change. It is unavailable during replay playback. This is a client-side restriction. Use it only where permitted.

## По-русски

**Home** открывает PHL, **End** открывает настройки. Обмен CPS выключен. Для включения откройте «Сервер», включите передачу и нажмите «Сохранить». Чтобы отключить передачу, снимите переключатель и сохраните. В Lite нажмите **End** и выберите нужное действие. Лига подключается отдельно.

**Камера шайбы** работает на площадке 53 × 29. В «Карте льда» задайте центр или используйте поле матча. Нажмите **I** на трибуне, мышью подберите ракурс. Камера плавно меняет высоту, учитывает препятствия и игроков. Для выхода снова нажмите **I**. Персонаж остаётся на месте. Камера доступна с трибун в обычном режиме, если вы не в составе активного матча. Режим наблюдателя Minecraft также поддерживается. Уточните правила сервера перед включением.

Откройте **Профиль → Карьера**. В карточке видны OVR по роли, результаты, лучшая серия побед, MVP и история переходов. Бронза даётся за 50–69 OVR, серебро за 70–79, золото за 80–93 и элита за 94–99. Без рейтинга карточка ледяная. Баланс и тег находятся в разделе **Управление**. В **Командах** нажмите **Сравнить**. В сравнении видны логотипы клубов, карточки и средний OVR. Нажмите на карточку, чтобы открыть профиль. В ставках кнопка **Сравнить составы** показывает тот же прогноз. Если судья уже заполнил заявку, расчёт учитывает её. До этого используются клубные составы. Игроки без рейтинга не снижают средний OVR. Чем меньше известных рейтингов, тем меньше влияние состава на прогноз. В мастерской стрелками под клюшкой выберите обмотку и сохраните оформление. След шайбы и эффекты льда выключаются отдельно.

## Build from source

Use a JDK 25 installation. Run `./gradlew build` on Linux or macOS and `.\gradlew.bat build` on Windows. The first build downloads dependencies. Artifacts appear in `build/libs`. The client files are `notpulse-2.51.0+26.3.jar` and `notpulse-lite-2.51.0+26.3.jar`. The separate observer artifact is for server owners and is not required by either client.

This repository contains client and observer source, build scripts and tests. The hosted league backend, production configuration, player data and credentials are excluded.

## Credits

Based on [CPS Limiter by F1xASASASA](https://github.com/F1xASASASA/cps_limiter) under MIT. Onest uses [SIL OFL 1.1](src/main/resources/assets/pulsecps/fonts/Onest-OFL.txt). ArenaClock provides the external clock integration. AI assisted substantially with the implementation, interface copy, translation and development of game effects, including generation of the tip sound. No live AI service is needed to play.
