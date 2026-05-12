## Лабораторная работа 2. Интеграция Istio

Требовалось:

- настроить `Gateway` для внешнего HTTP-доступа
- подключить `VirtualService` к `Gateway`
- направить трафик на основное приложение
- возвращать `404` для неизвестных маршрутов
- настроить `DestinationRule` для политики соединений
- включить `ISTIO_MUTUAL`
- реализовать задержку, таймаут и retry-политику для `POST /log`
- встроить настройку Istio в единый `deploy.sh`

### Использованные манифесты Istio

- `devops-infra/istio-gateway.yaml`
- `devops-infra/istio-virtualservice.yaml`
- `devops-infra/istio-destinationrule.yaml`

### Что настроено

#### 1. Gateway

В devops-infra/istio-gateway.yaml создан объект `Gateway`, который:

- использует `istio-ingressgateway`
- принимает HTTP-трафик на порту `80`
- работает для `hosts: ["*"]`

#### 2. VirtualService

В devops-infra/istio-virtualservice.yaml настроены два `VirtualService`:

- `java-app-ingress-virtualservice`
- `java-app-mesh-virtualservice`

Через них реализовано:

- маршрутизация входящих запросов на `java-app-service.default.svc.cluster.local`
- обработка известных путей приложения:
  - `/`
  - `/status`
  - `/logs`
  - `/swagger-ui.html`
  - `/v3/api-docs`
  - `/webjars/...`
- возврат `404 Not Found` для всех неизвестных маршрутов
- отдельная политика для `POST /log`

#### 3. DestinationRule

В devops-infra/istio-destinationrule.yaml настроен `DestinationRule` для `java-app-service.default.svc.cluster.local`.

Использованные параметры:

- алгоритм балансировки `LEAST_CONN`
- `maxConnections: 3`
- `http1MaxPendingRequests: 5`
- `tls.mode: ISTIO_MUTUAL`

#### 4. Политика доставки для POST /log

Для маршрута `POST /log` добавлены:

- retry policy до 2 попыток
- `timeout: 1s`
- fault delay `2s`

Технически это разделено на ingress-level и mesh-level правило:

- на входном маршруте задаются `timeout` и `retries`
- на внутреннем mesh-маршруте задаётся `delay`

### Обновлённый deploy.sh

Скрипт deploy.sh был доработан и теперь:

- проверяет наличие `kubectl` и `istioctl`
- выполняет `istioctl install --set profile=demo -y`
- ждёт готовности `istiod` и `istio-ingressgateway`
- включает `istio-injection=enabled` для `default` namespace
- применяет Kubernetes-манифесты приложения
- применяет Istio-манифесты
- перезапускает `java-app-deployment`
- перезапускает `istio-ingressgateway`, чтобы он подхватил новую маршрутизацию

Команда запуска

```bash
./deploy.sh
```

В отдельном терминале:

```bash
minikube service -n istio-system istio-ingressgateway --url
```

Этот терминал нужно оставить открытым на время проверки.

Далее во втором терминале можно сохранить адрес в переменную:

```bash
export INGRESS_URL=http://127.0.0.1:XXXXX
echo $INGRESS_URL
```

После этого выполняются проверки через `INGRESS_URL`.

#### Проверка основного маршрута

```bash
curl -i "$INGRESS_URL/status"
```

Ожидаемый результат:

- `HTTP/1.1 200 OK`
- заголовок `server: istio-envoy`
- JSON со статусом приложения

#### Проверка неизвестного маршрута

```bash
curl -i "$INGRESS_URL/wrong"
```

Ожидаемый результат:

- `HTTP/1.1 404 Not Found`

#### Проверка POST /log

```bash
curl -i -X POST "$INGRESS_URL/log" \
  -H "Content-Type: application/json" \
  -d '{"message":"istio-test"}'
```

Для этого маршрута в Istio уже настроены:

- delay `2s`
- timeout `1s`
- retries `2`

## Домашнее задание 3. Мониторинг через Prometheus

### Цель

В третьей части работы в существующую Kubernetes-систему был добавлен мониторинг через `Prometheus`.

Требовалось:

- развернуть Prometheus в кластере
- обеспечить сбор метрик приложения
- обеспечить сбор Istio/Envoy-метрик
- настроить автоматическое обнаружение целей через `kubernetes_sd_configs`
- встроить развёртывание мониторинга в `deploy.sh`

### Выбранный подход

Мониторинг был настроен через:

- отдельный `Namespace`
- `ServiceAccount`, `ClusterRole`, `ClusterRoleBinding`
- `ConfigMap` с `prometheus.yml`
- `Deployment`
- `Service`


### Что изменилось в deploy.sh

Скрипт deploy.sh был расширен и теперь:

- собирает `bootJar`
- пересобирает Docker-образ `java-app:1.0` прямо в Docker daemon Minikube
- устанавливает или обновляет Istio
- применяет обычные Kubernetes-манифесты
- применяет Prometheus-манифесты
- ждёт rollout `Prometheus`

### Результат работы

В результате проверки было подтверждено, что:

- приложение экспортирует Prometheus-метрики
- Prometheus собирает пользовательские метрики с `java-app-service`
- Prometheus собирает Istio/Envoy-метрики с sidecar контейнеров `istio-proxy`
- запросы `baseapp_log_requests_total`, `baseapp_log_requests_success_total`, `baseapp_log_requests_failure_total` возвращают данные
- запрос `istio_requests_total` также возвращает данные

### Итог

В третьем задании в систему был успешно добавлен мониторинг через `Prometheus`.

Итоговая конфигурация включает:

- пользовательские метрики приложения
- сбор метрик через `kubernetes_sd_configs`
- сбор Istio-метрик
- автоматическое развёртывание мониторинга через `deploy.sh`
