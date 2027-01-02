"use client";

import { useState } from "react";
import { CalendarPlus, Mail, Send } from "lucide-react";
import { useScheduleMeeting, useSendCrmEmail } from "@/features/sales/use-sales";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { cn } from "@/lib/utils";

type Mode = "NONE" | "EMAIL" | "MEETING";

export function EmailMeetingComposer({
  entityType,
  entityId,
  defaultRecipientEmail,
}: {
  entityType: "OPPORTUNITY" | "LEAD";
  entityId: string;
  defaultRecipientEmail?: string | null;
}) {
  const [mode, setMode] = useState<Mode>("NONE");
  const [feedback, setFeedback] = useState<{ type: "ok" | "err"; message: string } | null>(null);

  const [recipientEmail, setRecipientEmail] = useState(defaultRecipientEmail ?? "");
  const [emailSubject, setEmailSubject] = useState("");
  const [emailBody, setEmailBody] = useState("");

  const [meetingSubject, setMeetingSubject] = useState("");
  const [meetingStart, setMeetingStart] = useState("");
  const [durationMinutes, setDurationMinutes] = useState("60");
  const [attendeeEmail, setAttendeeEmail] = useState(defaultRecipientEmail ?? "");
  const [meetingDesc, setMeetingDesc] = useState("");

  const sendEmail = useSendCrmEmail();
  const scheduleMeeting = useScheduleMeeting();

  const toggleMode = (next: Mode) => {
    setFeedback(null);
    setMode((prev) => (prev === next ? "NONE" : next));
  };

  const handleSendEmail = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    try {
      await sendEmail.mutateAsync({
        entityType,
        entityId,
        recipientEmail: recipientEmail.trim(),
        subject: emailSubject.trim(),
        body: emailBody.trim(),
      });
      setEmailSubject("");
      setEmailBody("");
      setMode("NONE");
      setFeedback({
        type: "ok",
        message: "Đã đưa Email vào hàng đợi Outbox & ghi nhận vào Activities Timeline.",
      });
    } catch (err) {
      setFeedback({
        type: "err",
        message: err instanceof Error ? err.message : "Không thể gửi Email",
      });
    }
  };

  const handleScheduleMeeting = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!meetingStart) {
      setFeedback({ type: "err", message: "Vui lòng chọn thời gian bắt đầu cuộc họp." });
      return;
    }
    try {
      const startIso = new Date(meetingStart).toISOString();
      await scheduleMeeting.mutateAsync({
        entityType,
        entityId,
        subject: meetingSubject.trim(),
        description: meetingDesc.trim() || undefined,
        startAt: startIso,
        durationMinutes: Number(durationMinutes) || 60,
        attendeeEmail: attendeeEmail.trim() || undefined,
      });
      setMeetingSubject("");
      setMeetingStart("");
      setMeetingDesc("");
      setMode("NONE");
      setFeedback({
        type: "ok",
        message: "Đã đặt lịch họp (.ics sẵn sàng tải về & đã gửi lời mời qua Email Outbox nếu có email khách mời).",
      });
    } catch (err) {
      setFeedback({
        type: "err",
        message: err instanceof Error ? err.message : "Không thể đặt lịch họp",
      });
    }
  };

  return (
    <div className="space-y-2.5">
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          onClick={() => toggleMode("EMAIL")}
          className={cn(
            "inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition-colors",
            mode === "EMAIL"
              ? "border-blue-600 bg-blue-50 text-blue-700"
              : "border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
          )}
        >
          <Mail className="h-3.5 w-3.5" aria-hidden="true" />
          Gửi Email
        </button>
        <button
          type="button"
          onClick={() => toggleMode("MEETING")}
          className={cn(
            "inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition-colors",
            mode === "MEETING"
              ? "border-blue-600 bg-blue-50 text-blue-700"
              : "border-slate-200 bg-white text-slate-700 hover:bg-slate-50"
          )}
        >
          <CalendarPlus className="h-3.5 w-3.5" aria-hidden="true" />
          Đặt lịch họp (.ics)
        </button>
      </div>

      {feedback && (
        <div
          className={
            feedback.type === "ok"
              ? "rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs text-emerald-700"
              : "rounded-lg border border-rose-200 bg-rose-50 px-3 py-2 text-xs text-rose-700"
          }
        >
          {feedback.message}
        </div>
      )}

      {mode === "EMAIL" && (
        <form
          onSubmit={handleSendEmail}
          className="space-y-2 rounded-lg border border-blue-200 bg-blue-50/30 p-3"
        >
          <Input
            type="email"
            placeholder="Email người nhận..."
            value={recipientEmail}
            onChange={(e) => setRecipientEmail(e.target.value)}
            required
            className="h-9 bg-white text-xs"
          />
          <Input
            placeholder="Tiêu đề email..."
            value={emailSubject}
            onChange={(e) => setEmailSubject(e.target.value)}
            required
            className="h-9 bg-white text-xs"
          />
          <textarea
            rows={3}
            placeholder="Nội dung email..."
            value={emailBody}
            onChange={(e) => setEmailBody(e.target.value)}
            required
            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900"
          />
          <div className="flex justify-end gap-2">
            <Button
              type="button"
              variant="secondary"
              className="h-8 px-2.5 text-xs"
              onClick={() => setMode("NONE")}
            >
              Hủy
            </Button>
            <Button type="submit" className="h-8 px-3 text-xs" isLoading={sendEmail.isPending}>
              <Send className="mr-1 h-3.5 w-3.5" />
              Gửi Email
            </Button>
          </div>
        </form>
      )}

      {mode === "MEETING" && (
        <form
          onSubmit={handleScheduleMeeting}
          className="space-y-2 rounded-lg border border-blue-200 bg-blue-50/30 p-3"
        >
          <Input
            placeholder="Tiêu đề cuộc họp..."
            value={meetingSubject}
            onChange={(e) => setMeetingSubject(e.target.value)}
            required
            className="h-9 bg-white text-xs"
          />
          <div className="grid grid-cols-2 gap-2">
            <Input
              type="datetime-local"
              value={meetingStart}
              onChange={(e) => setMeetingStart(e.target.value)}
              required
              className="h-9 bg-white text-xs"
            />
            <Input
              type="number"
              min={15}
              max={480}
              placeholder="Phút (60)"
              value={durationMinutes}
              onChange={(e) => setDurationMinutes(e.target.value)}
              className="h-9 bg-white text-xs"
            />
          </div>
          <Input
            type="email"
            placeholder="Email khách mời (tùy chọn, tự gửi lời mời .ics)"
            value={attendeeEmail}
            onChange={(e) => setAttendeeEmail(e.target.value)}
            className="h-9 bg-white text-xs"
          />
          <Input
            placeholder="Nội dung / link họp (Google Meet, Zoom...)"
            value={meetingDesc}
            onChange={(e) => setMeetingDesc(e.target.value)}
            className="h-9 bg-white text-xs"
          />
          <div className="flex justify-end gap-2">
            <Button
              type="button"
              variant="secondary"
              className="h-8 px-2.5 text-xs"
              onClick={() => setMode("NONE")}
            >
              Hủy
            </Button>
            <Button
              type="submit"
              className="h-8 px-3 text-xs"
              isLoading={scheduleMeeting.isPending}
            >
              <CalendarPlus className="mr-1 h-3.5 w-3.5" />
              Lưu lịch họp
            </Button>
          </div>
        </form>
      )}
    </div>
  );
}
