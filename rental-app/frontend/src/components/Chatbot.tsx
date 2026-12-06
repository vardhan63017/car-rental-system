import { useEffect, useRef, useState } from 'react'
import { Bot, MessageCircle, Send, Sparkles, Trash2, X } from 'lucide-react'
import { apiPostJson } from '../api/client'
import type { ChatbotResponse } from '../types'

interface Msg {
  id: number
  from: 'bot' | 'user'
  text: string
}

const WELCOME =
  "Hi! I'm RentBot. I can check live car availability, hourly prices and your bookings. What can I help you with?"

const DEFAULT_SUGGESTIONS = [
  'Show available cars',
  'Cars under 80 per hour',
  'Automatic cars',
  'My bookings',
]

let seq = 1

export default function Chatbot() {
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState<Msg[]>([{ id: 0, from: 'bot', text: WELCOME }])
  const [suggestions, setSuggestions] = useState<string[]>(DEFAULT_SUGGESTIONS)
  const [input, setInput] = useState('')
  const [busy, setBusy] = useState(false)
  const [nudge, setNudge] = useState(false)
  const scrollRef = useRef<HTMLDivElement>(null)
  const inputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (open) {
      setNudge(false)
      window.setTimeout(() => inputRef.current?.focus(), 50)
    }
  }, [open])

  useEffect(() => {
    const timer = window.setTimeout(() => setNudge(true), 6000)
    return () => window.clearTimeout(timer)
  }, [])

  useEffect(() => {
    scrollRef.current?.scrollTo({ top: scrollRef.current.scrollHeight, behavior: 'smooth' })
  }, [messages, busy, open])

  const send = async (raw: string) => {
    const text = raw.trim()
    if (!text || busy) return
    setMessages((m) => [...m, { id: seq++, from: 'user', text }])
    setInput('')
    setBusy(true)
    try {
      const res = await apiPostJson<ChatbotResponse>('/api/chatbot/message', { message: text })
      setMessages((m) => [
        ...m,
        { id: seq++, from: 'bot', text: res.reply || 'Sorry, I did not catch that.' },
      ])
      setSuggestions(res.suggestions && res.suggestions.length ? res.suggestions : DEFAULT_SUGGESTIONS)
    } catch {
      setMessages((m) => [
        ...m,
        {
          id: seq++,
          from: 'bot',
          text: 'Sorry, I could not reach the assistant right now. Please try again in a moment.',
        },
      ])
    } finally {
      setBusy(false)
    }
  }

  const reset = () => {
    setMessages([{ id: seq++, from: 'bot', text: WELCOME }])
    setSuggestions(DEFAULT_SUGGESTIONS)
    setInput('')
    inputRef.current?.focus()
  }

  return (
    <div className="fixed bottom-5 right-5 z-50 flex flex-col items-end gap-3">
      {open && (
        <div
          role="dialog"
          aria-label="RentBot assistant"
          className="flex h-[30rem] max-h-[70vh] w-[23rem] max-w-[calc(100vw-2.5rem)] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl"
        >
          <div className="flex items-center justify-between bg-gradient-to-r from-brand-600 to-brand-700 px-4 py-3 text-white">
            <div className="flex items-center gap-2.5">
              <span className="relative flex h-9 w-9 items-center justify-center rounded-full bg-white/20">
                <Bot className="h-5 w-5" />
                <span className="absolute -bottom-0.5 -right-0.5 h-2.5 w-2.5 rounded-full border-2 border-brand-600 bg-emerald-400" />
              </span>
              <div>
                <p className="text-sm font-semibold leading-tight">RentBot</p>
                <p className="text-[11px] text-brand-100">
                  {busy ? 'Typing…' : 'Online · answers from live data'}
                </p>
              </div>
            </div>
            <div className="flex items-center gap-1">
              <button
                onClick={reset}
                aria-label="Clear chat"
                title="Clear chat"
                className="rounded p-1.5 transition hover:bg-white/20"
              >
                <Trash2 className="h-4 w-4" />
              </button>
              <button
                onClick={() => setOpen(false)}
                aria-label="Close chat"
                className="rounded p-1.5 transition hover:bg-white/20"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          </div>

          <div
            ref={scrollRef}
            className="chat-scroll flex-1 space-y-3 overflow-y-auto bg-slate-50 p-3"
            aria-live="polite"
          >
            {messages.map((m) => (
              <div key={m.id} className={`flex items-end gap-2 ${m.from === 'user' ? 'justify-end' : 'justify-start'}`}>
                {m.from === 'bot' && (
                  <span className="mb-0.5 flex h-6 w-6 flex-none items-center justify-center rounded-full bg-brand-100 text-brand-700">
                    <Bot className="h-3.5 w-3.5" />
                  </span>
                )}
                <div
                  className={`max-w-[80%] whitespace-pre-wrap break-words rounded-2xl px-3 py-2 text-sm ${
                    m.from === 'user'
                      ? 'rounded-br-sm bg-brand-600 text-white'
                      : 'rounded-bl-sm bg-white text-slate-700 shadow-sm ring-1 ring-slate-100'
                  }`}
                >
                  {m.text}
                </div>
              </div>
            ))}
            {busy && (
              <div className="flex items-end gap-2">
                <span className="mb-0.5 flex h-6 w-6 flex-none items-center justify-center rounded-full bg-brand-100 text-brand-700">
                  <Bot className="h-3.5 w-3.5" />
                </span>
                <div className="flex items-center gap-1 rounded-2xl rounded-bl-sm bg-white px-3 py-2.5 shadow-sm ring-1 ring-slate-100">
                  <span className="typing-dot" />
                  <span className="typing-dot" />
                  <span className="typing-dot" />
                </div>
              </div>
            )}
          </div>

          <div className="border-t border-slate-100">
            <div className="flex gap-1.5 overflow-x-auto px-3 pt-2 pb-1">
              {suggestions.slice(0, 5).map((q) => (
                <button
                  key={q}
                  onClick={() => send(q)}
                  disabled={busy}
                  className="flex flex-none items-center gap-1 rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-medium text-slate-600 transition hover:bg-brand-50 hover:text-brand-700 disabled:opacity-50"
                >
                  <Sparkles className="h-3 w-3" />
                  {q}
                </button>
              ))}
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault()
                send(input)
              }}
              className="flex items-center gap-2 p-3 pt-1.5"
            >
              <input
                ref={inputRef}
                value={input}
                onChange={(e) => setInput(e.target.value)}
                placeholder="Ask about cars, prices, bookings…"
                className="input flex-1"
                aria-label="Chat message"
              />
              <button
                type="submit"
                disabled={busy || !input.trim()}
                className="btn-primary px-3"
                aria-label="Send message"
              >
                <Send className="h-4 w-4" />
              </button>
            </form>
          </div>
        </div>
      )}

      <div className="flex items-center gap-2">
        {!open && nudge && (
          <button
            onClick={() => setOpen(true)}
            className="hidden items-center gap-1.5 rounded-full bg-white px-3 py-2 text-xs font-semibold text-brand-700 shadow-lg ring-1 ring-slate-200 transition hover:shadow-xl sm:flex"
          >
            <Sparkles className="h-3.5 w-3.5" />
            Need help? Ask RentBot
          </button>
        )}
        <button
          onClick={() => setOpen((v) => !v)}
          className="relative flex h-14 w-14 items-center justify-center rounded-full bg-brand-600 text-white shadow-lg transition hover:bg-brand-700 hover:shadow-xl"
          aria-label={open ? 'Close RentBot chat' : 'Open RentBot chat'}
        >
          {open ? <X className="h-6 w-6" /> : <MessageCircle className="h-6 w-6" />}
          {!open && (
            <span className="absolute -right-0.5 -top-0.5 flex h-3 w-3">
              <span className="absolute inline-flex h-full w-full animate-ping rounded-full bg-emerald-400 opacity-75" />
              <span className="relative inline-flex h-3 w-3 rounded-full bg-emerald-500" />
            </span>
          )}
        </button>
      </div>
    </div>
  )
}
