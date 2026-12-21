import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { Card, CardHeader } from '@wisefi/ui/components/card'
import '@wisefi/ui/globals.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <main className="mx-auto max-w-3xl px-4 py-8">
      <Card>
        <CardHeader>
          <h1 className="text-xl font-semibold">WiseFi · Giáo viên</h1>
        </CardHeader>
      </Card>
    </main>
  </StrictMode>,
)
