# Отчёт по лабораторной работе 1

## Тема работы
Развёртывание распределённой системы логирования и хранения с резервным копированием.

В рамках работы было реализовано Spring Boot-приложение на Java 21, подготовлен Docker-образ, а затем настроено 
развёртывание в Kubernetes 

## Цель
Развернуть пользовательское веб-приложение в Kubernetes и поэтапно построить вокруг него инфраструктуру

## Технологический стек

- Java 21
- Spring Boot 3.4.4
- Gradle
- Docker
- Minikube
- Kubernetes
- BusyBox для `DaemonSet` и `CronJob`


## Команда автоматического развёртывания

```bash
./deploy.sh
```

Скрипт применяет манифесты из `devops-infra` и ожидает готовности ключевых компонентов.

## Ход выполнения работы

### 1. Сборка приложения и контейнера

Сначала приложение было собрано через Gradle, после чего был подготовлен Docker-образ для последующего запуска в Minikube.

Основные команды:

```bash
./gradlew clean bootJar
eval $(minikube docker-env)
docker build -t java-app:1.0 .
```

### 2. Начальный запуск через Pod и ConfigMap

Для первоначальной проверки были созданы:

- `ConfigMap` с параметрами приложения
- отдельный `Pod`
- том для логов

Использованные манифесты:

- `devops-infra/configmap.yaml`
- `devops-infra/pod.yaml`

Команды:

```bash
kubectl apply -f devops-infra/configmap.yaml
kubectl apply -f devops-infra/pod.yaml
```

Результаты шага 2:

![Результат шага 2 — изображение 1](docs/report-images/report-image-01.png)
![Результат шага 2 — изображение 2](docs/report-images/report-image-02.png)
![Результат шага 2 — изображение 3](docs/report-images/report-image-03.png)

### 3. Развёртывание Deployment

После проверки одиночного Pod приложение было развернуто как `Deployment` с тремя репликами.

Использованный манифест:

- `devops-infra/deployment.yaml`

Команда:

```bash
kubectl apply -f devops-infra/deployment.yaml
```

Результат применения deployment:

![Применение deployment](docs/report-images/report-image-04.png)

После запуска deployment в кластере появились три pod приложения:

![Три реплики приложения](docs/report-images/report-image-05.png)

### 4. Настройка Service и проверка балансировки

Для доступа к приложению внутри кластера был создан `ClusterIP Service`.

Использованный манифест:

- `devops-infra/service.yaml`

Команда:

```bash
kubectl apply -f devops-infra/service.yaml
```

Для проверки балансировки был поднят временный pod с `curl`:

```bash
kubectl run curl-pod --image=curlimages/curl -it --rm -- sh
```

Из него выполнялись запросы к сервису:

```bash
for i in $(seq 1 10); do
  curl http://java-app-service/status
  echo "----"
done
```

Также был отправлен `POST`-запрос на запись лога. Лог записался в одну из реплик, что подтвердило корректную работу сервиса и логирования.

Результаты проверки логирования и балансировки:

![Проверка записи лога](docs/report-images/report-image-06.png)
![Проверка хранения логов](docs/report-images/report-image-07.png)
![Подтверждение корректной записи](docs/report-images/report-image-08.png)
![Запуск временного curl-pod](docs/report-images/report-image-09.png)
![Проверка HostName через Service](docs/report-images/report-image-10.png)

### 5. Изменение ConfigMap и повторная проверка

После изменения параметров в `ConfigMap` было видно, что новые значения не применяются автоматически к уже запущенным pod. После перезапуска pod новые параметры начали отдаваться приложением.

Это подтвердило стандартное поведение Kubernetes:

- изменение `ConfigMap` не перезапускает контейнеры автоматически

Иллюстрации:

![ConfigMap изменён, но pod ещё не перезапущены](docs/report-images/report-image-11.png)
![После рестарта применилось новое значение](docs/report-images/report-image-12.png)

### 6. Сбор логов через DaemonSet

Для выполнения пятого пункта задания был развернут `DaemonSet` `log-agent`, который запускается на каждом узле и читает логи приложения.

В финальной схеме для этой проверки использовался `hostPath`, чтобы и приложение, и `DaemonSet` работали с одним каталогом логов на узле.

Использованные манифесты:

- `devops-infra/deployment-with-hostpath.yaml`
- `devops-infra/daemonset.yaml`

Проверка проводилась так:

```bash
kubectl apply -f devops-infra/deployment-with-hostpath.yaml
kubectl apply -f devops-infra/daemonset.yaml
kubectl rollout restart deployment java-app-deployment
kubectl logs -f <log-agent-pod>
```

После отправки запроса:

```bash
kubectl exec -it curl-pod -- sh -c \
'curl -X POST http://java-app-service/log \
-H "Content-Type: application/json" \
-d "{\"message\":\"daemonset-check\"}"'
```

в логах `log-agent` появилась запись из `app.log`, что подтвердило корректную работу `DaemonSet`.

Иллюстрация:

![Проверка DaemonSet и log-agent](docs/report-images/report-image-13.png)

### 7. Архивирование логов через CronJob

Для выполнения шестого пункта задания был создан `CronJob`, который:

Использованный манифест:

- `devops-infra/cronjob.yaml`

Основной сценарий проверки:

```bash
kubectl apply -f devops-infra/cronjob.yaml
kubectl create job --from=cronjob/app-logs-archive app-logs-archive-manual-$(date +%s)
kubectl logs <pod-от-job>
```

Иллюстрации:

![Создание и проверка CronJob](docs/report-images/report-image-14.png)
![Проверка прохождения логов через CronJob](docs/report-images/report-image-15.png)

### 8. Автоматизация развёртывания

Для автоматизации был написан скрипт `deploy.sh`, который:

- применяет `ConfigMap`
- применяет `Pod`
- применяет `Service`
- применяет `Deployment`
- применяет `DaemonSet`
- применяет `CronJob`
- ждёт готовности ключевых ресурсов

Команда запуска:

```bash
./deploy.sh
```

## Вывод

В ходе лабораторной работы была построена полная цепочка развёртывания пользовательского приложения в Kubernetes.
