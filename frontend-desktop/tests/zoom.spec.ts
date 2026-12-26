// @vitest-environment node
import { describe, expect, it, vi } from 'vitest'
import { applyZoomInput, nextZoomFactor, zoomDirectionForKey } from '../main/zoom.js'

describe('desktop zoom shortcuts', () => {
  it('maps ctrl/cmd plus, minus and zero to zoom directions', () => {
    expect(zoomDirectionForKey({ control: true, key: '=' })).toBe('in')
    expect(zoomDirectionForKey({ control: true, key: '+' })).toBe('in')
    expect(zoomDirectionForKey({ meta: true, key: '-' })).toBe('out')
    expect(zoomDirectionForKey({ control: true, key: '0' })).toBe('reset')
    expect(zoomDirectionForKey({ key: '=' })).toBeNull()
    expect(zoomDirectionForKey({ control: true, alt: true, key: '=' })).toBeNull()
  })

  it('clamps zoom factors and resets to 100%', () => {
    expect(nextZoomFactor(1, 'in')).toBe(1.1)
    expect(nextZoomFactor(1.5, 'in')).toBe(1.5)
    expect(nextZoomFactor(1, 'out')).toBe(0.9)
    expect(nextZoomFactor(0.8, 'out')).toBe(0.8)
    expect(nextZoomFactor(1.25, 'reset')).toBe(1)
    expect(nextZoomFactor(Number.NaN, 'in')).toBe(1.1)
  })

  it('applies zoom only for supported shortcuts', () => {
    let factor = 1
    const window = {
      webContents: {
        getZoomFactor: vi.fn(() => factor),
        setZoomFactor: vi.fn((next) => {
          factor = next
        })
      }
    }
    expect(applyZoomInput(window, { type: 'keyDown', control: true, key: '+' })).toBe(1.1)
    expect(window.webContents.setZoomFactor).toHaveBeenCalledWith(1.1)
    expect(applyZoomInput(window, { type: 'keyDown', control: true, key: '-' })).toBe(1)
    expect(applyZoomInput(window, { type: 'keyDown', control: true, key: '0' })).toBe(1)
    expect(applyZoomInput(window, { type: 'keyDown', key: 'x' })).toBeNull()
  })
})
