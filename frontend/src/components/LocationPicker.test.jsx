import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import LocationPicker from './LocationPicker'

vi.mock('react-leaflet', () => ({
  MapContainer: () => null,
  Marker: () => null,
  TileLayer: () => null,
  useMap: () => ({
    flyTo: vi.fn(),
    getContainer: () => document.createElement('div'),
    invalidateSize: vi.fn(),
  }),
  useMapEvents: () => null,
}))

const place = {
  type: 'Feature',
  geometry: { type: 'Point', coordinates: [77.5946, 12.9716] },
  properties: { name: 'Bengaluru', country: 'India' },
}

beforeEach(() => {
  vi.useFakeTimers()
  vi.stubGlobal('fetch', vi.fn())
})

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

async function advanceSearch(delay = 600) {
  await act(async () => {
    vi.advanceTimersByTime(delay)
    await Promise.resolve()
    await Promise.resolve()
  })
}

describe('LocationPicker', () => {
  it('does not search until at least three characters are entered', async () => {
    render(<LocationPicker value={null} onChange={vi.fn()} />)
    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'NY' } })
    await advanceSearch()
    expect(fetch).not.toHaveBeenCalled()
  })

  it('debounces a search and selects the returned coordinates', async () => {
    fetch.mockResolvedValue({ ok: true, json: async () => ({ features: [place] }) })
    const onChange = vi.fn()
    render(<LocationPicker value={null} onChange={onChange} />)

    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'Bengaluru' } })
    await advanceSearch(599)
    expect(fetch).not.toHaveBeenCalled()
    await advanceSearch(1)

    expect(fetch).toHaveBeenCalledTimes(1)
    expect(fetch.mock.calls[0][0]).toContain('&limit=5&lang=en')
    fireEvent.click(screen.getByRole('option', { name: 'Bengaluru, India' }))
    expect(onChange).toHaveBeenCalledWith({ latitude: 12.9716, longitude: 77.5946 })
  })

  it('shows a search error and keeps manual coordinate inputs usable after a failed fetch', async () => {
    fetch.mockRejectedValue(new Error('offline'))
    const onChange = vi.fn()
    render(<LocationPicker value={null} onChange={onChange} />)

    fireEvent.change(screen.getByRole('combobox'), { target: { value: 'Bengaluru' } })
    await advanceSearch()
    expect(screen.getByRole('alert')).toHaveTextContent('enter coordinates manually')

    fireEvent.change(screen.getByLabelText('Latitude'), { target: { value: '12.5' } })
    expect(onChange).toHaveBeenLastCalledWith({ latitude: '12.5', longitude: '' })
  })

  it('clears the selected location', () => {
    const onChange = vi.fn()
    render(<LocationPicker value={{ latitude: 12, longitude: 77 }} onChange={onChange} />)
    fireEvent.click(screen.getByRole('button', { name: 'Clear location' }))
    expect(onChange).toHaveBeenCalledWith(null)
  })
})
