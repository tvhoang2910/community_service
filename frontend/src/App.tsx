import { useState } from "react";
import { Toaster } from "react-hot-toast";
import CommentsPage from "./pages/CommentsPage";

function App() {
  const [currentExamId, setCurrentExamId] = useState("1");

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <Toaster position="top-right" />
      <div className="max-w-6xl mx-auto px-4 py-8 sm:px-6 lg:px-8">
        <div className="mb-8 rounded-[2rem] bg-gradient-to-r from-blue-600 via-sky-500 to-cyan-500 p-1 shadow-2xl shadow-slate-900/10">
          <div className="rounded-[1.75rem] bg-white p-6 sm:p-8">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <p className="text-sm uppercase tracking-[0.3em] text-slate-500">
                  Community Service
                </p>
                <h1 className="mt-3 text-3xl font-semibold tracking-tight text-slate-900 sm:text-4xl">
                  Quản lý comment & reply đề thi
                </h1>
                <p className="mt-2 max-w-2xl text-slate-600 sm:text-base">
                  Giao diện đồng bộ với hệ thống, kết nối trực tiếp tới API
                  comment/reply của backend.
                </p>
              </div>
              <div className="grid gap-3 sm:auto-cols-max sm:grid-flow-col">
                <label className="flex flex-col gap-2 text-sm text-slate-600">
                  Mã đề thi
                  <input
                    type="number"
                    value={currentExamId}
                    onChange={(event) => setCurrentExamId(event.target.value)}
                    className="rounded-3xl border border-slate-200 bg-slate-50 px-4 py-3 text-slate-900 shadow-sm outline-none transition focus:border-blue-500 focus:ring-2 focus:ring-blue-100"
                  />
                </label>
              </div>
            </div>
          </div>
        </div>

        <CommentsPage examId={Number(currentExamId)} />
      </div>
    </div>
  );
}

export default App;
