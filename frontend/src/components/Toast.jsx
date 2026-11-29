import { createContext, useCallback, useContext, useState } from 'react'
import { createPortal } from 'react-dom'
import { AnimatePresence, motion } from 'framer-motion'
import { AlertCircle, CheckCircle2 } from 'lucide-react'

const ToastContext = createContext(() => {})
export const useToast = () => useContext(ToastContext)

export function ToastProvider({ children }) {
  const [items, setItems] = useState([])

  const push = useCallback((text, type = 'ok') => {
    const id = Math.random().toString(36).slice(2)
    setItems((s) => [...s.slice(-2), { id, text, type }])
    setTimeout(() => setItems((s) => s.filter((i) => i.id !== id)), 3200)
  }, [])

  return (
    <ToastContext.Provider value={push}>
      {children}
      {createPortal(
        <div className="toasts" aria-live="polite">
          <AnimatePresence initial={false}>
            {items.map((i) => (
              <motion.div
                key={i.id}
                layout
                className={`toast glass toast-${i.type}`}
                initial={{ opacity: 0, y: -14, scale: 0.95 }}
                animate={{ opacity: 1, y: 0, scale: 1 }}
                exit={{ opacity: 0, scale: 0.95, transition: { duration: 0.15 } }}
                transition={{ type: 'spring', stiffness: 500, damping: 34 }}
              >
                {i.type === 'error' ? <AlertCircle size={17} /> : <CheckCircle2 size={17} />}
                <span>{i.text}</span>
              </motion.div>
            ))}
          </AnimatePresence>
        </div>,
        document.body,
      )}
    </ToastContext.Provider>
  )
}
