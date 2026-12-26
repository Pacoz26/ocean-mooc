export function okResponse(data: unknown): Response {
  return {
    ok: true,
    status: 200,
    headers: new Headers(),
    json: async () => ({
      code: 'OK',
      message: 'success',
      data,
      timestamp: '2026-12-24T00:00:00Z'
    })
  } as unknown as Response
}

export function errorResponse(
  status: number,
  code: string,
  message: string,
  headers: Record<string, string> = {}
): Response {
  return {
    ok: false,
    status,
    headers: new Headers(headers),
    json: async () => ({
      code,
      message,
      data: null,
      timestamp: '2026-12-24T00:00:00Z'
    })
  } as unknown as Response
}

export function jsonBody(init: RequestInit | undefined): Record<string, unknown> {
  return JSON.parse(String(init?.body ?? '{}')) as Record<string, unknown>
}

export function buttonByText(
  container: { findAll: (selector: string) => Array<{ text: () => string }> },
  text: string
): {
  trigger: (event: string) => Promise<void>
  text: () => string
  attributes: (name: string) => string | undefined
} {
  const match = container
    .findAll('button')
    .find((button) => button.text().trim() === text) as
    | {
        trigger: (event: string) => Promise<void>
        text: () => string
        attributes: (name: string) => string | undefined
      }
    | undefined
  if (!match) {
    throw new Error(`button not found: ${text}`)
  }
  return match
}
