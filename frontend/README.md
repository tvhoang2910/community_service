# Community Service Frontend

Frontend này được tạo trong `community_service/frontend` để kết nối với API comment/reply của backend.

## Cách chạy

1. Mở terminal tại `community_service/frontend`.
2. Chạy `npm install`.
3. Chạy `npm run dev`.
4. Mở trình duyệt tại địa chỉ gợi ý của Vite (mặc định `http://localhost:5173`).

## API backend cần chạy

- `GET /comments/exam/{examId}`
- `POST /comments`

Nếu frontend và backend chạy trên port khác nhau, backend cần mở CORS.

## Các file chính

- `src/App.tsx`: giao diện chính, chọn `examId` và hiển thị trang comment.
- `src/pages/CommentsPage.tsx`: tải comment, hiển thị tree, gửi comment/reply.
- `src/components/CommentTree.tsx`: render comment và reply đệ quy.
- `src/components/CommentForm.tsx`: form nhập bình luận.
- `src/api/commentClient.ts`: kết nối axios tới `http://localhost:8080`.
