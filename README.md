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
