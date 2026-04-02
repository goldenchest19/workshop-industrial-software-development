# Лабораторная работа 1
1. сделали проект и проверили его работоспособность 
2. собрали образ ./gradlew clean bootJar 
3. выбрали пространство для докера из миникуба: eval $(minikube docker-env) 
4. Собрали докер контейнер docker build -t java-app:1.0 .   
5. Создали файлы конфиг-мапы и поды 
6. Применяем конфиг-мапу и поды
7. kubectl apply -f configmap.yaml и kubectl apply -f pod.yaml
8. Проверили тестирование папки и работоспособности сервиса
9. Напишем deployment.yaml и примением его kubectl apply -f deployment.yaml
10. Напишем service.yaml и примением его  kubectl apply -f service.yaml
11. Для проверки запустим временный под kubectl run curl-pod --image=curlimages/curl -it --rm -- sh 
12. И сделаем запрос с этого пода  for i in $(seq 1 10); do curl http://java-app-service/status; echo "----"; done 
13. теперь выполним изменение в конфиг мапе и примением его 
14. 