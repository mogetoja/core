# KranMC Core

Wszystkie pluginy KranMC w jednym: **KranMCCore**. Kazdy dawny plugin to modul, ktory mozna wlaczyc lub wylaczyc w `config.yml`.

## Wymagania
- Paper 1.21.x, Java 21
- LuckPerms (opcjonalnie, tylko dla modulu `awans`)

## Instalacja
1. Wrzuc `KranMCCore-1.0.0.jar` do `plugins/` i **usun stare pluginy** (InvSee, ChatCooldown, Komendy, DajItemy, Betatesty, AwansTitle, AddCommand, Sprawdzanie, DeathBackup).
2. Uruchom serwer. Przy pierwszym starcie dane starych pluginow (`plugins/<Nazwa>/`) sa **kopiowane** do `plugins/KranMCCore/<modul>/` (stary folder zostaje nietkniety).
3. Moduly wlaczasz i wylaczasz w `plugins/KranMCCore/config.yml` (sekcja `moduly`).

Config kazdego modulu: `plugins/KranMCCore/<modul>/config.yml`.

## Moduly i komendy
| Modul | Komendy |
|---|---|
| `komendy` | `/tp /gm /fly /flyspeed /vanish /god /msg /r /repair /ban /banip /tempban /tempbanip /unban /mute /tempmute /tempmuteip /unmute` |
| `chatcooldown` | `/chatcooldown reload`, cooldown na czacie |
| `invsee` | `/invsee` |
| `dajitemy` | `/dajeve /dajmiecz /dajtoolsy /dajseta /dajbanie /dajklate /dajspodnie /dajbuty` i `/adaj...` |
| `betatesty` | `/betatesty /abetatesty` |
| `addcommand` | `/addcommand /delcommand` |
| `sprawdzanie` | `/sprawdz /ustawmiejscesprawdzania /ustawczasbana /ustawmiejsceczystego` |
| `deathbackup` | `/backup /backup-odbierz /backup-verify /backup-history` |
| `awans` | `/awansuj /degraduj` (wymaga LuckPerms) |
| `eventowki` | `/eventowka /ustawexca` - Excalibur (rosnie z killami), Lizak (Speed II), Rog jednorozca (drewno i pajeczyny), Wiertlo (blok wraca po 10 min) |
| `sety` | `/ulepsz /ustawmaxseta` - gwiazdki 1-15, statystyki, bonus za pelny set (Vault opcjonalnie) |

## Permisje
Wszystkie permisje maja prefiks `krancore.` + dawna nazwa permisji. `krancore.*` daje wszystko.

| Permisja | Dawna | Domyslnie | Opis |
|---|---|---|---|
| `krancore.komendy.tp` | `komendy.tp` | OP | Uzywanie /tp |
| `krancore.komendy.gm` | `komendy.gm` | OP | Uzywanie /gm |
| `krancore.komendy.gm.others` | `komendy.gm.others` | OP | /gm na innych graczach |
| `krancore.komendy.fly` | `komendy.fly` | OP | Uzywanie /fly |
| `krancore.komendy.fly.others` | `komendy.fly.others` | OP | /fly na innych graczach |
| `krancore.komendy.flyspeed` | `komendy.flyspeed` | OP | Uzywanie /flyspeed |
| `krancore.komendy.flyspeed.others` | `komendy.flyspeed.others` | OP | /flyspeed na innych graczach |
| `krancore.komendy.vanish` | `komendy.vanish` | OP | Uzywanie /vanish |
| `krancore.komendy.vanish.others` | `komendy.vanish.others` | OP | /vanish na innych graczach |
| `krancore.komendy.god` | `komendy.god` | OP | Uzywanie /god |
| `krancore.komendy.god.others` | `komendy.god.others` | OP | /god na innych graczach |
| `krancore.komendy.vanish.bypass` | `komendy.vanish.bypass` | OP | Widzenie graczy w vanish |
| `krancore.komendy.msg` | `komendy.msg` | wszyscy | Uzywanie /msg |
| `krancore.komendy.r` | `komendy.r` | wszyscy | Uzywanie /r |
| `krancore.komendy.repair` | `komendy.repair` | OP | Uzywanie /repair (przedmiot w rece) |
| `krancore.komendy.repair.all` | `komendy.repair.all` | OP | Uzywanie /repair all |
| `krancore.komendy.ban` | `komendy.ban` | OP | Uzywanie /ban |
| `krancore.komendy.banip` | `komendy.banip` | OP | Uzywanie /banip |
| `krancore.komendy.tempban` | `komendy.tempban` | OP | Uzywanie /tempban |
| `krancore.komendy.tempbanip` | `komendy.tempbanip` | OP | Uzywanie /tempbanip |
| `krancore.komendy.unban` | `komendy.unban` | OP | Uzywanie /unban |
| `krancore.komendy.mute` | `komendy.mute` | OP | Uzywanie /mute |
| `krancore.komendy.tempmute` | `komendy.tempmute` | OP | Uzywanie /tempmute |
| `krancore.komendy.tempmuteip` | `komendy.tempmuteip` | OP | Uzywanie /tempmuteip |
| `krancore.komendy.unmute` | `komendy.unmute` | OP | Uzywanie /unmute |
| `krancore.chatcooldown.bypass` | `chatcooldown.bypass` | OP | Pomija cooldown na czacie |
| `krancore.chatcooldown.reload` | `chatcooldown.reload` | OP | Pozwala przeladowac konfiguracje |
| `krancore.invsee.use` | `invsee.use` | OP | Podglad ekwipunku |
| `krancore.invsee.edit` | `invsee.edit` | OP | Edycja ekwipunku (itemy, armor, offhand, crafting) |
| `krancore.dajitemy.daj` | `dajitemy.daj` | OP | Uzywanie komend /daj... |
| `krancore.dajitemy.admin` | `dajitemy.admin` | OP | Uzywanie komend /adaj... |
| `krancore.betatesty.admin` | `betatesty.admin` | OP | Dostęp do /abetatesty |
| `krancore.addcommand.admin` | `addcommand.admin` | OP | Tworzenie i usuwanie komend |
| `krancore.sprawdzanie.sprawdz` | `sprawdzanie.sprawdz` | OP |  |
| `krancore.sprawdzanie.ustaw` | `sprawdzanie.ustaw` | OP |  |
| `krancore.backup.nadaj` | `backup.nadaj` | OP | Komenda /backup - nadawanie, cofanie nadania i podglad backupow gracza |
| `krancore.backup.odbierz` | `backup.odbierz` | wszyscy | Komenda /backup-odbierz - odbieranie nadanych backupow |
| `krancore.backup.verify` | `backup.verify` | OP | Komenda /backup-verify - potwierdzanie, odrzucanie i podglad backupow do weryfikacji |
| `krancore.backup.verify.bypass` | `backup.verify.bypass` | OP | Backupy nadawane przez te osobe nie wymagaja weryfikacji |
| `krancore.backup.history` | `backup.history` | OP | Komenda /backup-history - historia backupow gracza |
| `krancore.backup.alerts` | `backup.alerts` | OP | Widzi na czacie informacje o nadaniach, odbiorach i weryfikacjach backupow |
| `krancore.awansuj.use` | `awansuj.use` | OP | Pozwala uzywac /awansuj i /degraduj |
| `krancore.awansuj.bypass` | `awansuj.bypass` | nikt | Zwalnia z limitu rang (mozna nadawac rangi wyzsze od swojej) - tylko dla wlascicieli |

| `krancore.sety.ulepsz` | - | wszyscy | /ulepsz |
| `krancore.sety.admin` | - | OP | /ustawmaxseta |

| `krancore.eventowki.admin` | - | OP | /eventowka, /ustawexca |

Uwaga: jesli nadawales stare permisje w LuckPerms, trzeba je podmienic na nowe (np. `komendy.tp` -> `krancore.komendy.tp`). W `modules/chatcooldown/config.yml` klucz `bypass-permission` tez wskazuje na `krancore.chatcooldown.bypass`.

## Budowanie
```
mvn package
```
Jar powstaje w `target/KranMCCore-1.0.0.jar`.

## Struktura
- `pl.kranmc.core.KranMCCore` - glowna klasa, laduje moduly wg `config.yml`
- `pl.kranmc.core.ModuleBase` - baza modulu (config, data folder, komendy)
- `pl.kranmc.core.modules.*` - dawne pluginy
