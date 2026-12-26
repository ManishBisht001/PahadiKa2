import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import Card from '../components/ui/Card';
import Icon from '../components/ui/Icon';
import StatePanel from '../components/ui/StatePanel';
import { apiUrl } from '../auth/AuthContext';
import { navigationItems } from '../data/navigation';

interface HeroSlide {
  id: string; eyebrow: string; title: string; description: string; alt: string;
  photographer: string; sourceUrl: string; license: string; licenseUrl: string; imageUrl: string;
}

const quickPaths = [
  { path: '/explore', icon: 'mountain' as const, eyebrow: 'Begin with a place', title: 'Explore the hills', description: 'Districts, local histories, and the places people carry with them.' },
  { path: '/boli-sikho', icon: 'speech' as const, eyebrow: 'Hear the language', title: 'Learn a boli', description: 'Words and stories shaped by Kumaoni, Garhwali, and Jaunsari voices.' },
  { path: '/sanskriti-gyan', icon: 'book' as const, eyebrow: 'Know the tradition', title: 'Discover culture', description: 'Everyday life, craft, food, music, and heritage across the region.' },
];

export default function HomePage() {
  const [slides, setSlides] = useState<HeroSlide[]>([]);
  const [slideIndex, setSlideIndex] = useState(0);
  const [slideError, setSlideError] = useState('');
  useEffect(() => {
    const controller = new AbortController();
    void fetch(apiUrl('/homepage/hero-slides'), { signal: controller.signal })
      .then(async (response) => { if (!response.ok) throw new Error('The photo carousel is unavailable right now.'); return await response.json() as HeroSlide[]; })
      .then((result) => setSlides(result))
      .catch((reason) => { if (!controller.signal.aborted) setSlideError(reason instanceof Error ? reason.message : 'The photo carousel is unavailable right now.'); });
    return () => controller.abort();
  }, []);
  const slide = slides[slideIndex];
  function moveSlide(direction: number) { setSlideIndex((index) => (index + direction + slides.length) % slides.length); }

  return (
    <div className="page page--home">
      <div className="foundation-ribbon">
        <span className="foundation-ribbon__dot" />
        <span>Project foundation preview</span>
        <span className="foundation-ribbon__divider">·</span>
        <span>Feature sections are planned and not yet built</span>
      </div>

      <section className="hero-panel" aria-labelledby="home-title">
        <div className="hero-panel__content">
          <p className="eyebrow hero-panel__eyebrow"><span /> A living culture, held together</p>
          <h1 id="home-title">The hills have<br /><em>many stories.</em></h1>
          <p className="hero-panel__intro">
            Find the words, places, traditions, and people that make Uttarakhand feel like home.
          </p>
          <p className="hero-panel__tagline" lang="hi">अपनो पहाड़, अपनी पहचान।</p>
          <div className="hero-panel__actions">
            <Link className="button button--light" to="/explore">
              <span>Explore Uttarakhand</span><span className="button__arrow" aria-hidden="true">↗</span>
            </Link>
            <Link className="hero-panel__text-link" to="/sanskriti-gyan">Discover our culture <span aria-hidden="true">→</span></Link>
          </div>
        </div>
        <div className="hero-panel__art" aria-label={slide ? `Photo: ${slide.alt}` : 'Himalayan landscape illustration'}>
          {slide && <img className="hero-panel__photo" src={apiUrl(slide.imageUrl)} alt={slide.alt} />}
          <div className="hero-panel__sun" />
          <div className="hero-panel__ridge hero-panel__ridge--back" />
          <div className="hero-panel__ridge hero-panel__ridge--middle" />
          <div className="hero-panel__ridge hero-panel__ridge--front" />
          <div className="hero-panel__aipan">
            <span /><span /><span /><span />
            <i />
          </div>
          <div className="hero-carousel" aria-live="polite">
            {slide ? <div className="hero-carousel__credit"><span>{slide.eyebrow} · {slide.title}</span><a href={slide.sourceUrl} target="_blank" rel="noreferrer">Photo: {slide.photographer}</a><a href={slide.licenseUrl} target="_blank" rel="noreferrer">{slide.license}</a></div> : <span className="hero-panel__art-caption">Himalaya · 30° N / 79° E</span>}
            {slides.length > 1 && <div className="hero-carousel__controls" aria-label="Hero photographs">
              <button type="button" onClick={() => moveSlide(-1)} aria-label="Previous photograph">←</button>
              {slides.map((item, index) => <button key={item.id} className={index === slideIndex ? 'is-current' : ''} type="button" aria-label={`Show photograph ${index + 1} of ${slides.length}`} aria-pressed={index === slideIndex} onClick={() => setSlideIndex(index)} />)}
              <button type="button" onClick={() => moveSlide(1)} aria-label="Next photograph">→</button>
            </div>}
          </div>
        </div>
        <div className="hero-panel__grain" aria-hidden="true" />
      </section>
      {slideError && <div className="hero-load-note"><StatePanel kind="error" title="Photos could not load" detail={slideError} /></div>}

      <section className="home-section home-section--paths" aria-labelledby="paths-title">
        <div className="section-heading">
          <div>
            <p className="eyebrow">Find your way in</p>
            <h2 id="paths-title">Start with what calls to you.</h2>
          </div>
          <p className="section-heading__aside">A culture is more than one story.<br />Choose a thread and follow it.</p>
        </div>
        <div className="path-grid">
          {quickPaths.map((path, index) => (
            <Link to={path.path} className={`path-card path-card--${index + 1}`} key={path.path}>
              <span className="path-card__topline">
                <span className="path-card__icon"><Icon name={path.icon} size={20} /></span>
                <span className="path-card__number">0{index + 1}</span>
              </span>
              <span className="path-card__eyebrow">{path.eyebrow}</span>
              <strong>{path.title}</strong>
              <span className="path-card__description">{path.description}</span>
              <span className="path-card__arrow" aria-hidden="true">↗</span>
            </Link>
          ))}
        </div>
      </section>

      <section className="home-section home-section--scope" aria-labelledby="scope-title">
        <div className="scope-intro">
          <p className="eyebrow">Made to remember</p>
          <h2 id="scope-title">A home for what<br /><em>should not be lost.</em></h2>
          <p>From the sound of a familiar word to the shape of a village roof, PahadiKa is being built to make cultural knowledge easier to find, learn, and pass on.</p>
          <Link className="inline-link" to="/pahadi-rang">See the project’s planned spaces <span aria-hidden="true">→</span></Link>
        </div>
        <Card className="scope-card" tone="tinted">
          <div className="scope-card__top">
            <span className="scope-card__seal" aria-hidden="true"><Icon name="festival" size={24} /></span>
            <span className="eyebrow">The PahadiKa promise</span>
          </div>
          <blockquote>Culture belongs to the people who live it, speak it, and keep it alive.</blockquote>
          <div className="scope-card__footer">
            <span>Learn with care</span><span>Share with respect</span><span>Keep it living</span>
          </div>
        </Card>
      </section>

      <section className="home-section home-section--map" aria-label="Planned PahadiKa sections">
        <div className="map-heading">
          <span className="map-heading__label">A first look at the journey</span>
          <span className="map-heading__line" />
          <span className="map-heading__count">{navigationItems.length} spaces planned</span>
        </div>
        <div className="map-links">
          {navigationItems.slice(3).map((item, index) => (
            <Link to={item.path} className="map-link" key={item.path}>
              <span className="map-link__index">0{index + 4}</span>
              <span className="map-link__icon"><Icon name={item.icon} size={18} /></span>
              <span>{item.label}</span>
              <span className="map-link__arrow" aria-hidden="true">↗</span>
            </Link>
          ))}
        </div>
      </section>

      <div className="home-bottom-note">
        <span className="home-bottom-note__ornament" aria-hidden="true">✳</span>
        <p>Built from the ground up, with Uttarakhand at the heart of it.</p>
      </div>
    </div>
  );
}

