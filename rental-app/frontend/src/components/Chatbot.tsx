import { useEffect, useRef, useState } from 'react'
import { Bot, MessageCircle, Send, X } from 'lucide-react'
import { apiPostJson } from '../api/client'
import type { ChatbotResponse } from '../types'

interface Msg {
  id: number
  from: 'bot' | 'user'
  text: string
}

const WELCOME =
  "Hi! I'm RentBot. I can help you find available cars, check hourly prices, and explain how booking works. What are you looking for?"

const QUICK = ['Show available cars', 'Cars under ₹80/hour', 'How do I book?', 'My bookings']

let seq = 1

export default function Chatbot() {
  const [open, setOpen] = useState(false)
  const [messages, setMessages] = useState<Msg[]>([{ id: 0, from: 'bot', text: WELCOME }])
  const [input, setInput] = useState('')
  const [busy, setBusy] = useState(false)
  const scrollRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    scrollRef.current?.scrollTo({ top: scrollRef.current.scrollHeight, behavior: 'smooth' })
  }, [messages, open])

  const reveal = (full: string) =>
    new Promise<void>((resolve) => {
      const id = seq++
      setMessages((m) => [...m, { id, from: 'bot', text: '' }])
      const words = full.split(' ')
      let i = 0
      const timer = window.setInterval(() => {
        i += 1
        const partial = words.slice(0, i).join(' ')
        setMessages((m) => m.map((msg) => (msg.id === id ? { ...msg, text: partial } : msg)))
        if (i >= words.length) {
          window.clearInterval(timer)
          resolve()
        }
      }, 22)
    })

  const send = async (raw: string) => {
    const text = raw.trim()
    if (!text || busy) return
    setMessages((m) => [...m, { id: seq++, from: 'user', text }])
    setInput('')
    setBusy(true)
    try {
      const res = await apiPostJson<ChatbotResponse>('/api/chatbot/message', { message: text })
      await reveal(res.reply || 'Sorry, I did not catch that.')
    } catch {
      await reveal('Sorry, I could not reach the assistant right now. Please try again in a moment.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="fixed bottom-5 left-5 z-50">
      {open && (
        <div className="mb-3 flex h-[28rem] w-[22rem] max-w-[calc(100vw-2.5rem)] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl">
          <div className="flex items-center justify-between bg-brand-600 px-4 py-3 text-white">
            <div className="flex items-center gap-2">
              <span className="flex h-8 w-8 items-center justify-center rounded-full bg-white/20">
                <Bot className="h-5 w-5" />
              </span>
              <div>
                <p className="text-sm font-semibold leading-tight">RentBot</p>
                <p className="text-[11px] text-brand-100">Online · replies instantly</p>
              </div>
            </div>
            <button onClick={() => setOpen(false)} aria-label="Close chat" className="rounded p-1 hover:bg-white/20">
              <X className="h-5 w-5" />
            </button>
          </div>

          <div ref={scrollRef} className="chat-scroll flex-1 space-y-3 overflow-y-auto bg-slate-50 p-3">
            {messages.map((m) => (
              <div key={m.id} className={`flex ${m.from === 'user' ? 'justify-end' : 'justify-start'}`}>
                <div
                  className={`max-w-[80%] whitespace-pre-wrap rounded-2xl px-3 py-2 text-sm ${
                    m.from === 'user'
                      ? 'rounded-br-sm bg-brand-600 text-white'
                      : 'rounded-bl-sm bg-white text-slate-700 shadow-sm ring-1 ring-slate-100'
                  }`}
                >
                  {m.text}
                  {m.from === 'bot' && busy && m.id === messages[messages.length - 1].id && (
                    <span className="typing-cursor" />
                  )}
                </div>
              </div>
            ))}
            {busy && messages[messages.length - 1]?.text === '' && (
              <div className="flex justify-start">
                <div className="rounded-2xl rounded-bl-sm bg-white px-3 py-2 text-sm text-slate-400 shadow-sm ring-1 ring-slate-100">
                  typing…
                </div>
              </div>
            )}
          </div>

          <div className="flex flex-wrap gap-1.5 border-t border-slate-100 px-3 pt-2">
            {QUICK.map((q) => (
              <button
                key={q}
                onClick={() => send(q)}
                disabled={busy}
                className="rounded-full bg-slate-100 px-2.5 py-1 text-[11px] font-medium text-slate-600 transition hover:bg-brand-50 hover:text-brand-700 disabled:opacity-50"
              >
                {q}
              </button>
            ))}
          </div>

          <form onSubmit={(e) => { e.preventDefault(); send(input) }} className="flex items-center gap-2 p-3">
            <input
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask about cars, prices, booking…"
              className="input flex-1"
              aria-label="Chat message"
            />
            <button type="submit" disabled={busy || !input.trim()} className="btn-primary px-3" aria-label="Send">
              <Send className="h-4 w-4" />
            </button>
          </form>
        </div>
      )}

      <button
        onClick={() => setOpen((v) => !v)}
        className="flex h-14 w-14 items-center justify-center rounded-full bg-brand-600 text-white shadow-lg transition hover:bg-brand-700 hover:shadow-xl"
        aria-label="Open RentBot chat"
      >
        {open ? <X className="h-6 w-6" /> : <MessageCircle className="h-6 w-6" />}
      </button>
    </div>
  )
}
