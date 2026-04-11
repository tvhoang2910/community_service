# Community Service (exam_bank)

Tai lieu nay mo ta module community_service theo source code hien tai.

## 1. Tong quan

Community Service phu trach comment system cho Exam Bank:

- Tao comment cho bai thi online.
- Reply comment (co gioi han do sau thread).
- Vote comment (up/down/toggle).
- Pin/unpin comment.
- Lay danh sach comment theo exam va tra ve dang tree.
- Enrich ten tac gia/reply-to tac gia thong qua auth_service internal API.

Context path mac dinh:

- /api/v1/community

## 2. Tech stack

- Java 21
- Spring Boot 4.0.3
- Spring MVC + Validation
- Spring Security OAuth2 Resource Server (JWT)
- Spring Data JPA (PostgreSQL)
- RestTemplate de goi auth_service
- Maven Wrapper (mvnw/mvnw.cmd)

## 3. Runtime requirements

Bat buoc:

- PostgreSQL
- JDK 21

Nen co:

- auth_service (de resolve display name user)

Khong bat buoc cho core comment flow hien tai:

- Redis (duoc khai bao property/dependency, nhung khong duoc su dung trong logic chinh)

## 4. Run local

### 4.1 Environment variables

```bash
PORT=8084

DATABASE_URL=jdbc:postgresql://localhost:5432/exam_bank_db
DATABASE_USERNAME=postgres
DATABASE_PASSWORD=postgres

JWT_ISSUER=auth_service
JWT_SECRET_BASE64=<same-base64-secret-as-auth-service>

AUTH_SERVICE_BASE_URL=http://localhost:8080
NOTIFICATION_INTERNAL_TOKEN=change-me-secret

REDIS_HOST=localhost
REDIS_PORT=6379
```

Luu y quan trong:

- JWT_ISSUER va JWT_SECRET_BASE64 phai trung voi auth_service, vi community_service validate access token tu auth_service.
- NOTIFICATION_INTERNAL_TOKEN phai trung voi token phia auth_service internal endpoint dang yeu cau.

### 4.2 Run service

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Build:

```powershell
.\mvnw.cmd clean package
```

Test:

```powershell
.\mvnw.cmd test
```

## 5. API map

Tat ca endpoint ben duoi la relative path theo context /api/v1/community.

### 5.1 Endpoints

- POST /comments
- POST /comments/{id}/vote
- POST /comments/{id}/pin
- GET /comments/exam/{id}

Security policy:

- Tat ca endpoint tren deu can access token hop le.
- Config security chi permit /actuator/health va /error, nhung module hien tai khong khai bao actuator dependency.

## 6. JWT va security behavior

- Service chay o mode stateless.
- JWT duoc verify HS256 bang auth.jwt.secret.
- JWT validator yeu cau:
  - issuer hop le
  - claim role ton tai
  - claim userId ton tai va > 0
- role claim duoc map thanh authority dang ROLE_<role>.

Nguon user context:

- userId: claim userId
- email: claim sub
- role: claim role

CORS hien tai:

- Allowed origin hardcode: http://localhost:5173

## 7. Nghiep vu comment

### 7.1 Tao comment

Endpoint:

- POST /comments

Request fields:

- userId (required)
- targetId (required)
- parentId (optional)
- content (required, 1..2000 chars)

Behavior:

- targetType duoc set co dinh la ONLINE_EXAM.
- Neu token co userId thi service uu tien userId trong token.
- Neu token khong co userId, service fallback userId tu request body.
- Neu parentId co gia tri:
  - replyToUserId = userId cua parent duoc request
  - service gioi han do sau thread toi da 3 cap

Depth rule:

- Neu nguoi dung reply vao comment qua sau (> cap 3), parent se duoc "clamp" len ancestor phu hop de giu max depth.

### 7.2 Lay comment theo exam

Endpoint:

- GET /comments/exam/{id}

Behavior:

- Lay tat ca comment theo targetType=ONLINE_EXAM va targetId=examId.
- Build tree theo parentId.
- Neu du lieu bi mo coi (parent khong ton tai), comment do duoc day len root de khong mat du lieu hien thi.
- Tinh toan:
  - upvotes/downvotes tu bang comment_votes
  - userVote cua current user (neu da login va tung vote)
  - replyCount cho tung node
- Goi auth_service internal API de map:
  - authorName
  - replyToAuthorName

## 8. Vote behavior

Endpoint:

- POST /comments/{id}/vote

Request:

- voteType: UP | DOWN

Rule:

- User phai authenticated va co userId trong JWT claim.
- Neu chua co vote truoc do: tao vote moi.
- Neu vote moi giong vote cu: toggle thanh NONE.
- Neu vote moi khac vote cu: doi sang vote moi.

Response tra ve CommentResponse da cap nhat:

- upvotes
- downvotes
- userVote

## 9. Pin behavior

Endpoint:

- POST /comments/{id}/pin

Request:

- pinned: true|false

Behavior:

- Set trang thai pin/unpin cho comment.
- Tra ve CommentResponse moi sau khi save.
- Hien tai chua co role guard rieng cho pin (chi can authenticated).

## 10. Data model

### 10.1 comments

Cac cot quan trong:

- id
- user_id
- target_type (ONLINE_EXAM | DOCUMENT)
- target_id
- content
- pinned
- upvotes
- downvotes
- parent_id
- reply_to_user_id
- created_at, created_by, modified_at, modified_by

### 10.2 comment_votes

Cac cot quan trong:

- id
- user_id
- comment_id
- vote_type (UP | DOWN | NONE)

Constraint:

- unique index tren (user_id, comment_id)

## 11. Auth service integration

Community service khong con goi auth_service internal HTTP endpoint.

Thay vao do service consume auth.events (routing key user profile sync) de cap nhat projection cache local:

- UserProfileSyncConsumer nhan message user profile sync
- UserProfileCacheService luu userId -> fullName/premium/role/active
- Comment API enrich authorName/replyToAuthorName tu projection cache local

Neu cache chua co du lieu:

- Service fallback null-safe (khong fail API comment)
- Du lieu se duoc bo sung khi event sync tiep theo den

Ghi chu migration:

- Internal endpoint cu cua auth da duoc danh dau DEPRECATED va co sunset date.

## 12. Error format

Global exception handler hien tai tra ve:

```json
{
  "error": "<message>"
}
```

Status mac dinh:

- 400 cho RuntimeException va MethodArgumentNotValidException

Ghi chu:

- GlobalExceptionHandler bat RuntimeException truoc, nen mot so loi runtime (vd NoSuchElementException) hien tai cung ra 400.

## 13. Payload examples

### 13.1 Create comment

```json
{
  "userId": 101,
  "targetId": 5001,
  "content": "De nay chat luong rat tot"
}
```

### 13.2 Reply comment

```json
{
  "userId": 101,
  "targetId": 5001,
  "parentId": 900,
  "content": "Cam on thay/cac ban"
}
```

### 13.3 Vote comment

```json
{
  "voteType": "UP"
}
```

### 13.4 Pin comment

```json
{
  "pinned": true
}
```

### 13.5 CommentResponse (rut gon)

```json
{
  "id": 900,
  "userId": 101,
  "authorName": "Nguyen Van A",
  "parentId": null,
  "replyToUserId": null,
  "replyToAuthorName": null,
  "content": "Noi dung comment",
  "createdAt": "2026-04-10T10:15:00Z",
  "upvotes": 5,
  "downvotes": 1,
  "pinned": false,
  "replyCount": 2,
  "userVote": "UP",
  "replies": []
}
```

## 14. Test scope hien co

Module dang co test cho:

- Controller integration test (CommentControllerTest)
- Service unit test (CommentServiceTest)
- Repository integration test (CommentRepositoryTest)
- Context load test (CommunityServiceApplicationTests)

## 15. Source references

Cac file can doc nhanh:

- src/main/java/com/exam_bank/community_service/controller/CommentController.java
- src/main/java/com/exam_bank/community_service/service/CommentService.java
- src/main/java/com/exam_bank/community_service/service/AuthUserLookupClient.java
- src/main/java/com/exam_bank/community_service/config/WebSecurityConfig.java
- src/main/resources/application.properties
