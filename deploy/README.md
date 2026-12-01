# Сервер для DSH: телефон работает без твоего ПК

Приложение — окно к веб-интерфейсу DSH. Чтобы оно открывалось, когда компьютер выключен, интерфейс должен где-то жить постоянно. Три варианта, от простого к сложному.

| Вариант | ПК включён? | Стоимость | Что получится |
|---|---|---|---|
| VPS + Docker + Caddy | нет | ~3–5 $/мес | домен с HTTPS, доступ откуда угодно |
| Домашний сервер/NAS + Tailscale | нет | 0 | доступ из любой сети, без белого IP |
| Termux на самом телефоне | нет | 0 | агент живёт в телефоне (экспериментально) |

## 1. VPS: Docker + Caddy

На сервере (Ubuntu 24.04, 1 ГБ RAM хватит):

```bash
# Docker
curl -fsSL https://get.docker.com | sh

# DSH
git clone <этот-репозиторий> dsh-android && cd dsh-android/deploy
sudo docker compose up -d --build

# HTTPS: домен A-записью на IP сервера, затем
sudo docker run --rm -v caddy_data:/data -v "$PWD/Caddyfile:/etc/caddy/Caddyfile" \
  -p 80:80 -p 443:443 caddy:2
```

Токен-URL печатается в лог и меняется при каждом запуске:

```bash
sudo docker compose logs web | grep -o 'http://[^ ]*token=[^ ]*'
```

В приложении: меню → **Адрес** → заменить `http://127.0.0.1:8080` на свой домен, токен оставить:

```
https://dsh.example.com/?token=…
```

Cookie привязана к хосту из заголовка `Host`, поэтому `Caddyfile` передаёт его как есть (`header_up Host {host}`) — иначе будет 401.

## 2. Домашний сервер + Tailscale

Подходит, если VPS не хочется, а ПК выключается. Tailscale ставится на сервер и на телефон, оба получают адрес `100.x.y.z`, порт наружу открывать не нужно.

```bash
# на сервере
curl -fsSL https://tailscale.com/install.sh | sh
sudo tailscale up
curl -fsSL https://deb.nodesource.com/setup_24.x | sudo -E bash -
sudo apt install -y nodejs
sudo npm install -g @deepseek-ai/dsh@0.2.2-rc.5
sudo cp dsh.service /etc/systemd/system/ && sudo systemctl enable --now dsh
sudo journalctl -u dsh | grep -o 'http://[^ ]*token=[^ ]*'
```

В приложении адрес — `http://100.x.y.z:8080/?token=…`. `serve.ps1` на ПК после этого не нужен.

## 3. Termux: DSH на самом телефоне

Экспериментально и не проверено: `dsh` требует Node ≥ 24.9, а в Termux версия Node зависит от репозитория F-Droid.

```bash
pkg install nodejs-lts git
npm install -g @deepseek-ai/dsh@0.2.2-rc.5
dsh web --host 127.0.0.1 --port 8080
```

В приложении адрес — `http://127.0.0.1:8080/?token=…`. Агент тогда работает с файлами телефона (Termux-песочница), а не с проектом на ПК. Если npm ругается на версию Node — вариант отпадает до появления Node 24 в Termux.

## Что важно знать

- **Токен одноразовый.** `dsh web` печатает новый URL при каждом старте; после перезапуска адрес в приложении нужно обновить. Постоянного пароля у интерфейса нет.
- **Профиль и чаты лежат в томе.** В Docker это том `dsh-data` (`HOME=/data`), в systemd — `/srv/dsh`. Удалить том = потерять историю.
- **Агент умеет запускать команды на хосте.** Сервер с DSH — это сервер с шеллом для модели. Не выставляй его в интернет без HTTPS и без пароля у SSH.
- **Ключи API** (DeepSeek, SYNTX) живут в `~/.dsh/.credentials.yaml` на сервере — настрой их там заново или скопируй файл.
