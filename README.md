<div align="center">

<img src="docs/neuroface-banner.svg" alt="NEUROFACE — real-time facial capture" width="100%"/>

# NEUROFACE

### Android facial capture · MediaPipe · UDP

**Преврати фронтальную камеру Android в источник данных о мимике и движениях лица для экспериментов с PC facial tracking.**

[Repository](https://github.com/JIbIC/NEUROFACE) · [Builds](https://github.com/JIbIC/NEUROFACE/actions)

</div>

---

## О проекте

**NEUROFACE** — экспериментальное Android-приложение для захвата мимики в реальном времени. Оно использует фронтальную камеру смартфона и **MediaPipe Face Landmarker**, обрабатывает лицо и передаёт полученные данные на компьютер по локальной сети через UDP.

Проект создаётся с прицелом на использование в facial animation и экспериментах с **inZOI / Live Link Hub**. Совместимость с конкретными принимающими приложениями и их форматами данных пока проверяется — текущая версия отправляет собственный JSON-пакет, а не официальный протокол Apple ARKit Live Link Face.

## Возможности прототипа

| Возможность | Статус |
|---|---|
| Захват с фронтальной камеры Android | Реализуется |
| Face Landmarker на базе MediaPipe | Реализуется |
| Facial landmarks и blendshape scores | Передаются в JSON |
| Передача данных на ПК по UDP | Реализуется |
| Ручной ввод IP-адреса и UDP-порта | Есть в интерфейсе |
| Подключение к inZOI / Live Link Hub | Требует проверки совместимости |

> Количество и качество доступных точек зависят от модели MediaPipe, условий съёмки и положения лица. Оценка взгляда по камере смартфона не эквивалентна аппаратному eye-tracking.

## Как это работает

```text
Android front camera
        ↓
MediaPipe Face Landmarker
        ↓
Facial landmarks + blendshape scores
        ↓
JSON over UDP / Wi-Fi
        ↓
PC receiver
```

## Подключение

1. Подключи смартфон и компьютер к одной локальной сети.
2. Узнай локальный IPv4-адрес компьютера.
3. Введи IP компьютера и UDP-порт в NEUROFACE.
4. Запусти захват и проверь, что UDP-пакеты приходят на компьютер.

**Порт по умолчанию в текущей конфигурации:** `11111`.

Убедись, что входящий UDP-трафик на выбранный порт разрешён в брандмауэре Windows.

## Сборка APK

APK собирается автоматически через **GitHub Actions** после отправки изменений в репозиторий.

- Открой вкладку [Actions](https://github.com/JIbIC/NEUROFACE/actions).
- Выбери последний запуск workflow **Build NEUROFACE APK**.
- После успешного завершения скачай артефакт сборки в разделе **Artifacts**.

Если workflow завершился ошибкой, APK не публикуется как готовый релиз.

## Технологии

- Kotlin/Java toolchain — Android app (Java)
- Android CameraX
- MediaPipe Tasks Vision — Face Landmarker
- UDP sockets
- Gradle · Android Gradle Plugin
- GitHub Actions

## Статус проекта

<sub>Early development · Experimental prototype · Not an official inZOI, Krafton, Epic Games or Apple product.</sub>

NEUROFACE развивается итеративно: сначала стабильный захват и передача данных, затем проверка совместимости с целевым PC-приёмником и настройка отображения мимики.

---

<div align="center">

**NEUROFACE** — your face, your signal.

</div>
