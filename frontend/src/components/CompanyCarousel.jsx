import { useCallback, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useCompanies } from '../contexts/useCompanies'
import { useJobsData } from '../contexts/useJobsData'

// How long each slide stays before the next one (also the length of the progress bar animation)
const SLIDE_DURATION_MS = 5000
const MAX_SLIDES = 8
// A finger has to move at least this far sideways to count as a swipe
const SWIPE_THRESHOLD_PX = 50

const companyPath = (name) =>
  `/companies/${name.toLowerCase().replace(/\s+/g, '-').replace(/[^a-z0-9-]/g, '')}`

// People who asked their system for less motion get no auto-play and no sliding
const prefersReducedMotion = () =>
  typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

/**
 * Image carousel (slideshow) of the companies with the most open jobs: one logo per slide.
 * Moves on by itself every 5 seconds, and also with the arrows, the dots, the keyboard (← →) or a swipe.
 * Stops while the mouse is over it or a control inside it has focus.
 */
const CompanyCarousel = () => {
  const { companies } = useCompanies()
  const { jobs } = useJobsData()
  const [current, setCurrent] = useState(0)
  const [paused, setPaused] = useState(false)
  const [reducedMotion] = useState(prefersReducedMotion)
  const touchStartX = useRef(null)

  const slides = useMemo(() => companies
    .filter(company => company.logo)
    .map(company => ({ ...company, openJobs: jobs.filter(job => job.companyId === company.id).length }))
    .sort((a, b) => b.openJobs - a.openJobs)
    .slice(0, MAX_SLIDES), [companies, jobs])

  const count = slides.length
  // The list can get shorter after a refresh: never point past its end
  const index = count ? current % count : 0
  const autoPlay = !reducedMotion && count > 1

  const next = useCallback(() => setCurrent(i => (i + 1) % count), [count])
  const previous = useCallback(() => setCurrent(i => (i - 1 + count) % count), [count])

  const handleKeyDown = (event) => {
    if (event.key === 'ArrowRight') {
      event.preventDefault()
      next()
    } else if (event.key === 'ArrowLeft') {
      event.preventDefault()
      previous()
    }
  }

  const handleTouchStart = (event) => {
    touchStartX.current = event.touches[0].clientX
  }

  const handleTouchEnd = (event) => {
    if (touchStartX.current === null) return
    const distance = event.changedTouches[0].clientX - touchStartX.current
    touchStartX.current = null
    if (distance <= -SWIPE_THRESHOLD_PX) next()
    if (distance >= SWIPE_THRESHOLD_PX) previous()
  }

  // Paused while focus is anywhere inside; moving focus between the buttons inside does not count as leaving
  const handleBlur = (event) => {
    if (!event.currentTarget.contains(event.relatedTarget)) {
      setPaused(false)
    }
  }

  if (count === 0) {
    return null
  }

  return (
    <section className="py-20 bg-white dark:bg-gray-900">
      <div className="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="text-center mb-10">
          <h2 className="text-3xl md:text-5xl font-black text-gray-900 dark:text-white mb-4">
            Featured <span className="bg-gradient-to-r from-primary-600 to-purple-600 bg-clip-text text-transparent">Companies</span>
          </h2>
          <p className="text-lg text-gray-600 dark:text-gray-300">The companies with the most open positions right now</p>
        </div>

        <div
          role="region"
          aria-roledescription="carousel"
          aria-label="Featured companies"
          tabIndex={0}
          onKeyDown={handleKeyDown}
          onMouseEnter={() => setPaused(true)}
          onMouseLeave={() => setPaused(false)}
          onFocus={() => setPaused(true)}
          onBlur={handleBlur}
          onTouchStart={handleTouchStart}
          onTouchEnd={handleTouchEnd}
          className="relative overflow-hidden rounded-3xl shadow-xl border-2 border-gray-200 dark:border-gray-700 focus:outline-none focus-visible:ring-4 focus-visible:ring-primary-400"
        >
          {/* The slides sit side by side; moving the whole row left by 100% per slide shows the next one */}
          <div
            className="flex transition-transform duration-700 ease-in-out motion-reduce:transition-none"
            style={{ transform: `translateX(-${index * 100}%)` }}
            aria-live={autoPlay && !paused ? 'off' : 'polite'}
          >
            {slides.map((company, i) => {
              const active = i === index
              return (
                <div
                  key={company.id}
                  role="group"
                  aria-roledescription="slide"
                  aria-label={`${i + 1} of ${count}: ${company.name}`}
                  aria-hidden={!active}
                  className="w-full shrink-0"
                >
                  <div className="grid md:grid-cols-2 items-center gap-8 p-8 md:p-12 min-h-[22rem] bg-gradient-to-br from-primary-50 via-white to-purple-50 dark:from-gray-800 dark:via-gray-800 dark:to-purple-950/30">
                    <div className="flex justify-center">
                      <div className="w-44 h-44 md:w-56 md:h-56 bg-white rounded-3xl shadow-lg flex items-center justify-center p-6">
                        <img
                          src={company.logo}
                          alt={`${company.name} logo`}
                          loading={i === 0 ? 'eager' : 'lazy'}
                          className="max-w-full max-h-full object-contain"
                        />
                      </div>
                    </div>

                    {/* A new key each time the slide becomes active restarts the fade-in animation */}
                    <div key={`${company.id}-${active}`} className={`text-center md:text-left ${active ? 'animate-fadeInUp' : ''}`}>
                      {company.industry && (
                        <span className="inline-block px-3 py-1 mb-4 rounded-full text-sm font-semibold bg-primary-100 text-primary-700 dark:bg-primary-900/40 dark:text-primary-300">
                          {company.industry}
                        </span>
                      )}
                      <h3 className="text-3xl font-black text-gray-900 dark:text-white mb-3">{company.name}</h3>
                      {company.description && (
                        <p className="text-gray-600 dark:text-gray-300 mb-4 line-clamp-3">{company.description}</p>
                      )}
                      <p className="text-sm text-gray-500 dark:text-gray-400 mb-6">
                        {company.locations.length > 0 && <>📍 {company.locations.join(', ')} • </>}
                        💼 {company.openJobs} open {company.openJobs === 1 ? 'position' : 'positions'}
                      </p>
                      <Link
                        to={companyPath(company.name)}
                        tabIndex={active ? 0 : -1}
                        className="inline-flex items-center px-6 py-3 rounded-xl font-semibold text-white bg-gradient-to-r from-primary-600 to-purple-600 hover:from-primary-700 hover:to-purple-700 transition-colors"
                      >
                        View company
                      </Link>
                    </div>
                  </div>
                </div>
              )
            })}
          </div>

          {count > 1 && (
            <>
              <button
                type="button"
                onClick={previous}
                aria-label="Previous company"
                className="absolute left-3 top-1/2 -translate-y-1/2 w-11 h-11 rounded-full bg-white/90 dark:bg-gray-700/90 text-gray-800 dark:text-white shadow-lg flex items-center justify-center hover:bg-white dark:hover:bg-gray-600"
              >
                <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M15 19l-7-7 7-7" />
                </svg>
              </button>
              <button
                type="button"
                onClick={next}
                aria-label="Next company"
                className="absolute right-3 top-1/2 -translate-y-1/2 w-11 h-11 rounded-full bg-white/90 dark:bg-gray-700/90 text-gray-800 dark:text-white shadow-lg flex items-center justify-center hover:bg-white dark:hover:bg-gray-600"
              >
                <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2.5} d="M9 5l7 7-7 7" />
                </svg>
              </button>
            </>
          )}

          {/* Progress bar: a CSS animation that fills in 5 seconds. When it ends, the next slide comes, so pausing
              the animation (mouse over, focus) also pauses the slideshow, exactly where it was.
              key={index} starts it again from empty on every slide. */}
          {autoPlay && (
            <div className="absolute bottom-0 left-0 right-0 h-1 bg-gray-200/60 dark:bg-gray-700/60">
              <div
                key={index}
                onAnimationEnd={next}
                className="h-full bg-gradient-to-r from-primary-500 to-purple-500 animate-carousel-progress"
                style={{ animationDuration: `${SLIDE_DURATION_MS}ms`, animationPlayState: paused ? 'paused' : 'running' }}
              />
            </div>
          )}
        </div>

        {count > 1 && (
          <div className="flex justify-center gap-2 mt-6">
            {slides.map((company, i) => (
              <button
                key={company.id}
                type="button"
                onClick={() => setCurrent(i)}
                aria-label={`Show ${company.name}`}
                aria-current={i === index}
                className={`h-3 rounded-full transition-all duration-300 ${
                  i === index ? 'w-8 bg-primary-600 dark:bg-primary-400' : 'w-3 bg-gray-300 dark:bg-gray-600 hover:bg-gray-400'
                }`}
              />
            ))}
          </div>
        )}
      </div>
    </section>
  )
}

export default CompanyCarousel
