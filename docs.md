# Feign Client trong Spring Cloud là gì? Tại sao phải tách thành một file Client?

Đây là một câu hỏi rất quan trọng khi học **Microservices với Spring Cloud**.

File `AirlineClient` chính là một **Feign Client**. Mục đích của nó là giúp một service gọi API của service khác mà **không cần tự viết code HTTP (RestTemplate, WebClient, HttpURLConnection,...)**.

---

# 1. Bài toán trong Microservices

Giả sử hệ thống có các service sau:

```
                Gateway
                   |
    ---------------------------------
    |               |              |
Flight Service  Airline Service  Booking Service
```

- **Flight Service** quản lý chuyến bay.
- **Airline Service** quản lý hãng hàng không.
- **Booking Service** quản lý việc đặt vé.

Khi `Flight Service` cần lấy thông tin hãng hàng không, nó phải gọi API của `Airline Service`.

Có hai cách để làm điều này.

---

# 2. Cách 1 - Gọi HTTP trực tiếp

Ví dụ sử dụng `RestTemplate`

```java
RestTemplate restTemplate = new RestTemplate();

AirlineResponse airline =
    restTemplate.getForObject(
        "http://airline-core-service/api/airlines/1",
        AirlineResponse.class
    );
```

Hoặc dùng `WebClient`

```java
WebClient.create()
        .get()
        .uri(...)
```

## Nhược điểm

- URL xuất hiện khắp nơi
- Code dài
- Khó đọc
- Khó bảo trì
- Khó mock khi test
- Phải tự xử lý timeout
- Phải tự xử lý lỗi
- Phải tự deserialize JSON

---

# 3. Cách 2 - Dùng Feign Client

Ta chỉ cần khai báo một interface

```java
@FeignClient(name = "airline-core-service")
public interface AirlineClient {

    @GetMapping("/api/airlines/{id}")
    AirlineResponse getAirlineById(@PathVariable Long id);

}
```

Sau đó trong Service chỉ việc gọi

```java
@Service
@RequiredArgsConstructor
public class FlightService {

    private final AirlineClient airlineClient;

    public FlightDTO getFlight(Long id){

        AirlineResponse airline =
                airlineClient.getAirlineById(1L);

        ...

    }

}
```

Nhìn giống như đang gọi một method Java bình thường.

Thực tế bên dưới Feign sẽ tự gửi HTTP Request.

---

# 4. Tại sao phải tách thành một file Client?

Giả sử không có `AirlineClient`.

Trong `FlightService`

```java
RestTemplate restTemplate = ...
restTemplate.getForObject(...)
```

Sau này `BookingService` cũng cần gọi Airline.

Lại phải viết

```java
RestTemplate restTemplate = ...
```

Sau này

```
NotificationService
PaymentService
TicketService
```

đều phải copy đoạn code HTTP.

Kết quả

```
FlightService
    RestTemplate

BookingService
    RestTemplate

TicketService
    RestTemplate

NotificationService
    RestTemplate
```

Code bị lặp rất nhiều.

---

Nếu tách thành

```java
AirlineClient
```

thì mọi nơi chỉ cần

```java
private final AirlineClient airlineClient;
```

và gọi

```java
airlineClient.getAirlineById(...)
```

Toàn bộ logic HTTP nằm ở một nơi duy nhất.

---

# 5. Feign Client thực chất là gì?

Feign Client là một **HTTP Client được Spring sinh tự động**.

Bạn chỉ khai báo interface

```java
public interface AirlineClient
```

Spring sẽ tự tạo implementation.

Ví dụ bạn gọi

```java
airlineClient.getAirlineById(5L);
```

Spring sẽ sinh ra class tương tự

```java
class AirlineClientImpl implements AirlineClient {

    @Override
    public AirlineResponse getAirlineById(Long id){

        // gửi HTTP Request

        GET http://airline-core-service/api/airlines/5

        // nhận JSON

        // convert thành AirlineResponse

        return response;

    }

}
```

Bạn không cần viết class này.

Spring tạo Proxy động (Dynamic Proxy).

---

# 6. @FeignClient hoạt động như thế nào?

```java
@FeignClient(
        name = "airline-core-service",
        fallback = AirlineClientFallback.class
)
```

Khi Spring Boot khởi động

```
Spring Boot Startup

        │

        ▼

Scan toàn bộ project

        │

        ▼

Phát hiện @FeignClient

        │

        ▼

Sinh Dynamic Proxy

        │

        ▼

Đăng ký thành Bean

        │

        ▼

Inject vào Service
```

Khi bạn gọi

```java
airlineClient.getAirlineById(10L);
```

luồng hoạt động sẽ là

```
FlightService

      │

      ▼

AirlineClient

      │

      ▼

Feign

      │

      ▼

HTTP Request

      │

      ▼

Airline Service

      │

      ▼

JSON

      │

      ▼

AirlineResponse
```

---

# 7. Tại sao lại là interface?

Đây là điểm đặc biệt của OpenFeign.

Bạn chỉ khai báo

```java
public interface AirlineClient
```

Spring sẽ tự sinh class implement.

Điều này giúp

- Không cần viết code HTTP
- Không cần tạo object
- Không cần parse JSON
- Không cần viết implementation

---

# 8. AirlineClient giống như "Contract"

File này mô tả toàn bộ API của `Airline Service`.

Ví dụ

Airline Service có API

```java
@RestController
@RequestMapping("/api/airlines")
public class AirlineController {

    @GetMapping("/{id}")
    public AirlineResponse getAirline(Long id){

    }

}
```

Thì bên Flight Service chỉ cần

```java
@FeignClient(name="airline-core-service")
public interface AirlineClient {

    @GetMapping("/api/airlines/{id}")
    AirlineResponse getAirlineById(Long id);

}
```

Hai bên gần như giống hệt nhau.

Khác nhau ở vai trò.

Controller

```
Nhận Request
```

Feign Client

```
Gửi Request
```

---

# 9. Phân tích từng method trong AirlineClient

## Method 1

```java
@GetMapping("/api/airlines/admin")
AirlineResponse getAirlineByOwner(
        @RequestHeader("X-User-Id") Long userId
);
```

Nếu gọi

```java
client.getAirlineByOwner(100L);
```

Feign sẽ gửi

```
GET /api/airlines/admin

Header

X-User-Id:100
```

---

## Method 2

```java
@GetMapping("/api/airlines/{airlineId}")
AirlineResponse getAirlineById(
        @PathVariable Long airlineId
);
```

Nếu gọi

```java
client.getAirlineById(15L);
```

Feign gửi

```
GET

/api/airlines/15
```

Server trả về

```json
{
  "id":15,
  "name":"Vietnam Airlines"
}
```

Feign convert JSON thành

```java
AirlineResponse
```

---

## Method 3

```java
@GetMapping("/api/aircrafts/{id}")
AircraftResponse getAircraftById(
        @PathVariable("id") Long id
);
```

Nếu gọi

```java
client.getAircraftById(30L);
```

Feign gửi

```
GET

/api/aircrafts/30
```

---

## Method 4

```java
@GetMapping("/api/airlines/by-iata")
List<AirlineResponse> getAirlinesByIataCodes(
        @RequestParam("codes") List<String> codes
);
```

Nếu gọi

```java
client.getAirlinesByIataCodes(
        List.of("VN","QH")
);
```

Feign sẽ gửi

```
GET

/api/airlines/by-iata

?codes=VN&codes=QH
```

---

## Method 5

```java
@GetMapping("/api/airlines/by-alliance")
List<AirlineResponse> getAirlinesByAlliance(
        @RequestParam("alliance") String alliance
);
```

Nếu gọi

```java
client.getAirlinesByAlliance("SkyTeam");
```

Feign gửi

```
GET

/api/airlines/by-alliance

?alliance=SkyTeam
```

---

# 10. Fallback dùng để làm gì?

```java
@FeignClient(
    name = "airline-core-service",
    fallback = AirlineClientFallback.class
)
```

Giả sử

```
Flight Service

↓

Airline Service

↓

Timeout
```

Nếu không có fallback

```
Exception

↓

Lỗi

↓

API bị fail
```

Nếu có fallback

Spring sẽ gọi

```java
@Component
public class AirlineClientFallback
        implements AirlineClient{

    @Override
    public AirlineResponse getAirlineById(Long id){

        return new AirlineResponse();

    }

}
```

Nhờ vậy hệ thống không bị crash.

Có thể

- Trả dữ liệu mặc định
- Ghi log
- Thông báo service đang bảo trì
- Thực hiện degrade service

---

# 11. Ưu điểm của Feign Client

- Không cần viết code HTTP
- Không cần RestTemplate
- Không cần WebClient
- Code rất ngắn
- Dễ đọc
- Dễ test
- Dễ mock
- Dễ mở rộng
- Tự parse JSON
- Hỗ trợ Load Balancer
- Hỗ trợ Service Discovery
- Hỗ trợ Timeout
- Hỗ trợ Retry
- Hỗ trợ Fallback

---

# 12. Luồng hoạt động đầy đủ

```
                   Người dùng

                        │

                        ▼

                  FlightController

                        │

                        ▼

                  FlightService

                        │

                        ▼

                 AirlineClient (Feign)

                        │

                        ▼

                 HTTP Request

                        │

                        ▼

                AirlineController

                        │

                        ▼

                 AirlineService

                        │

                        ▼

                 AirlineRepository

                        │

                        ▼

                    Database

                        │

                        ▼

                  AirlineResponse

                        │

                        ▼

                 FlightService

                        │

                        ▼

                 FlightController

                        │

                        ▼

                      JSON
```

---

# 13. Tổng kết

`AirlineClient` tồn tại để:

- Đóng vai trò là HTTP Client gọi sang `Airline Service`.
- Che giấu toàn bộ logic HTTP.
- Giúp code giống như đang gọi method Java thông thường.
- Tập trung toàn bộ API của `Airline Service` vào một nơi.
- Tránh lặp code giữa nhiều service.
- Dễ bảo trì khi API thay đổi.
- Hỗ trợ Service Discovery thông qua tên service (`airline-core-service`).
- Hỗ trợ Load Balancing khi có nhiều instance.
- Hỗ trợ Retry, Timeout và Fallback.
- Dễ mock trong Unit Test.

---

# 14. Một câu dễ nhớ

Trong Microservices:

- **Controller** → Nhận HTTP Request từ client.
- **Service** → Xử lý business logic.
- **Feign Client** → Gửi HTTP Request sang service khác.
- **Repository** → Làm việc với Database.

Hay nói ngắn gọn:

```
Controller
      ↓
Service
      ↓
Feign Client
      ↓
HTTP
      ↓
Service khác
      ↓
Database
```

Đây là kiến trúc chuẩn được sử dụng trong hầu hết các dự án Spring Cloud Microservices hiện nay.



# Docker 

```yml
docker pull nginx

docker rmi nginx  # xóa docker image này ra khỏi local

docker images # list docker

docker run nginx # chạy docker 

docker run -d nginx
```

# Docker `run` với và không có `-d`

## `docker run nginx`

``` bash
docker run nginx
```

Container chạy ở **foreground** (gắn với terminal hiện tại).

-   Hiển thị log trực tiếp trên terminal.
-   Terminal bị chiếm.
-   Nhấn `Ctrl + C` sẽ dừng container.

## `docker run -d nginx`

``` bash
docker run -d nginx
```

`-d` (detached mode) giúp container chạy ở **background**.

-   Terminal được trả lại ngay.
-   Docker in ra **Container ID**.
-   Xem container:

``` bash
docker ps
```

-   Xem log:

``` bash
docker logs <container-id>
```

## So sánh

  ------------------------------------------------------------------------------------
Lệnh                    Chế độ              Log             Terminal
  ----------------------- ------------------- --------------- ------------------------
`docker run nginx`      Foreground          Hiển thị ngay   Bị chiếm

`docker run -d nginx`   Background          Dùng            Không bị chiếm
`docker logs`
  ------------------------------------------------------------------------------------

## Khi nào dùng?

-   **Không có `-d`**: Debug, theo dõi log.
-   **Có `-d`**: Chạy dịch vụ như Nginx, MySQL, Redis, Kafka.

Ví dụ:

``` bash
docker run -d -p 8080:80 nginx
```

-   `-d`: chạy nền.
-   `-p 8080:80`: ánh xạ cổng `8080` trên máy host tới cổng `80` trong
    container.


`run -D` nó sẽ ra  cái id 

```yml
docker run -D nginx
# c62ee.......

docker run -d --name manh-nginx nginx

docker run -d --name manh-nginx-with-port -p 8080:80 nginx 
```


# Giải thích lệnh Docker

```bash
docker run -d --name manh-nginx-with-port -p 8080:80 nginx
```

---

# Phân tích từng thành phần

| Thành phần | Ý nghĩa |
|------------|----------|
| `docker run` | Tạo và chạy một container mới từ image. |
| `-d` | Chạy container ở chế độ **Detached Mode** (chạy nền). |
| `--name manh-nginx-with-port` | Đặt tên cho container là **manh-nginx-with-port**. |
| `-p 8080:80` | Ánh xạ cổng **8080** của máy host tới cổng **80** trong container. |
| `nginx` | Image được dùng để tạo container. |

---

# Ý nghĩa của từng tham số

## 1. `docker run`

Lệnh này dùng để:

- Tạo một container mới từ image.
- Khởi động container ngay sau khi tạo.

Ví dụ:

```bash
docker run nginx
```

Docker sẽ:

1. Kiểm tra image `nginx` đã tồn tại chưa.
2. Nếu chưa có thì tự động pull từ Docker Hub.
3. Tạo container.
4. Chạy container.

---

## 2. `-d` (Detached Mode)

```bash
docker run -d nginx
```

Container sẽ chạy ở **background** (chạy nền).

Đặc điểm:

- Terminal được trả lại ngay.
- Không hiển thị log trực tiếp.
- Docker trả về Container ID.

Ví dụ:

```text
9c6cbb9d82f0c8cdbb5f8c0a...
```

Muốn xem log:

```bash
docker logs <container-id>
```

---

## 3. `--name`

```bash
--name manh-nginx-with-port
```

Đặt tên cho container.

Nếu không đặt tên:

```bash
docker run nginx
```

Docker sẽ tự sinh tên:

```text
happy_turing
kind_pasteur
```

Đặt tên giúp dễ quản lý:

```bash
docker stop manh-nginx-with-port

docker start manh-nginx-with-port

docker logs manh-nginx-with-port
```

---

## 4. `-p 8080:80`

Đây là phần quan trọng nhất.

Cú pháp:

```bash
-p <host-port>:<container-port>
```

Ví dụ:

```bash
-p 8080:80
```

Có nghĩa là:

- **8080** là cổng trên máy thật (Host).
- **80** là cổng bên trong container.

---

# Luồng hoạt động

```text
                Máy của bạn (Host)
        +-----------------------------+
        |                             |
        |  http://localhost:8080      |
        |              │              |
        |              ▼              |
        |          Port 8080          |
        +--------------│--------------+
                       │
                  Docker Bridge
                       │
                       ▼
        +-----------------------------+
        |       Nginx Container       |
        |                             |
        |      Nginx lắng nghe        |
        |         Port 80             |
        +-----------------------------+
```

Khi mở:

```text
http://localhost:8080
```

Docker sẽ chuyển request đến:

```text
Container
     ↓
Port 80
     ↓
Nginx
     ↓
Trả về HTML
```

---

# Có thể đổi cổng Host

Ví dụ:

```bash
docker run -d -p 3000:80 nginx
```

Truy cập:

```text
http://localhost:3000
```

Hoặc:

```bash
docker run -d -p 9999:80 nginx
```

Truy cập:

```text
http://localhost:9999
```

Lưu ý:

- Cổng bên trái (`3000`, `8080`, `9999`) là cổng trên máy host.
- Cổng bên phải (`80`) là cổng trong container.

---

# 5. `nginx`

Đây là tên image.

Docker sẽ:

- Tìm image `nginx` trong máy.
- Nếu chưa có thì tự pull từ Docker Hub.
- Sau đó tạo container từ image này.

---

# Kiểm tra container

Xem các container đang chạy:

```bash
docker ps
```

Ví dụ:

```text
CONTAINER ID   IMAGE   PORTS                  NAMES
8c7d9ab12345   nginx   0.0.0.0:8080->80/tcp   manh-nginx-with-port
```

Ý nghĩa:

```text
0.0.0.0:8080 -> 80/tcp
```

Docker đang chuyển:

```text
Host:8080
      │
      ▼
Container:80
```

---

# Kiểm tra trên trình duyệt

Mở:

```text
http://localhost:8080
```

Nếu thành công sẽ thấy:

```text
Welcome to nginx!
```

---

# Tóm tắt

```bash
docker run -d --name manh-nginx-with-port -p 8080:80 nginx
```

| Thành phần | Chức năng |
|------------|-----------|
| `docker run` | Tạo và chạy container |
| `-d` | Chạy nền (Detached Mode) |
| `--name` | Đặt tên container |
| `-p 8080:80` | Ánh xạ cổng Host 8080 → Container 80 |
| `nginx` | Image dùng để tạo container |

## Luồng tổng quát

```text
Browser
   │
   ▼
http://localhost:8080
   │
   ▼
Host Port 8080
   │
   ▼
Docker Port Mapping
   │
   ▼
Container Port 80
   │
   ▼
Nginx
   │
   ▼
HTML Response
```

khi chạy 

```yml
docker run -d --name manh-nginx-with-port -p 8080:80 nginx

# sẽ ra 1 cái id => tương tự như run -D
```

khi đó chạy `localhost:8080` => sẽ ra được cái cổng của nginx

chạy mysql
```yml
docker run -D --name manh-mysql-db -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=mydb -p 3307:3306 mysql:8

docker exec -it manh-mysql-db bash
# sẽ ra được terminal này =>  bash-5.1# 

bash-5.1# mysql -u root -p
#Enterpassword => nhập pass vào 
# => sẽ ra mysql> => code được mysql ở đây => craete database trong đây
```

# triển khai docker cho dự án

thêm thư viện trong `pom.yml`

```yml
<plugin>
				<groupId>com.google.cloud.tools</groupId>
				<artifactId>jib-maven-plugin</artifactId>
				<version>3.5.1</version>
				<configuration>
					<to>
						<image>manh/gds-airline:1.0.0</image>
					</to>
				</configuration>
			</plugin>
```

sau đó vào terminal => cd vào services/airline-core-service => mvn clean install => mvn compile jib:dockerBuild => docker jib:dockerBuild

tương tự với các service khác 