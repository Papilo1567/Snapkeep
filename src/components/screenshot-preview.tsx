import { ArrowUpRight, Check, Coffee, Heart, Music2, Sparkles, Star } from 'lucide-react';
import type { Screenshot } from '@/hooks/useScreenshotManager';

// Deliberately authored sample screenshot interfaces, not a user's real gallery.
export function ScreenshotPreview({ kind }: { kind: Screenshot['kind'] }) {
  return <div className={`sample-screen sample-${kind}`} aria-label={`Sample ${kind} screenshot`} role="img">
    <div className="sample-top"><span>9:41</span><span>••• ▰</span></div>
    {kind === 'travel' && <><div className="sample-nav">elsewhere <ArrowUpRight size={12}/></div><div className="landscape"><div className="sun"/><div className="hill hill-back"/><div className="hill hill-front"/><div className="little-house"/></div><div className="sample-copy"><small>LEAVE THE EVERYDAY</small><strong>A slower kind<br/>of Sunday.</strong><p>Your next little escape awaits.</p><span className="sample-cta">Find your elsewhere ↗</span></div></>}
    {kind === 'receipt' && <><div className="receipt-content"><Coffee size={30}/><strong>GOOD COMPANY</strong><small>COFFEE & SMALL THINGS</small><div className="receipt-rule"/><p>Oat milk latte <span>4.50</span></p><p>Almond croissant <span>3.80</span></p><div className="receipt-rule"/><p>Total <b>8.30</b></p><div className="receipt-check"><Check size={14}/> Paid, thank you!</div><small>See you around ☺</small></div></>}
    {kind === 'recipe' && <><div className="sample-nav">the good plate <Heart size={12}/></div><div className="food-art"><div className="plate"><div className="food food-one"/><div className="food food-two"/><div className="food food-three"/><span>✦</span></div></div><div className="sample-copy"><small>FRESH & SIMPLE</small><strong>Your new favorite<br/>green bowl.</strong><p>20 minutes · 2 servings</p><div className="sample-stars">★★★★★ <span>4.9 (128)</span></div></div></>}
    {kind === 'design' && <><div className="sample-nav">form & feeling <Sparkles size={12}/></div><div className="design-art"><div/><div/><div/></div><div className="sample-copy"><small>THE INSPIRATION EDIT</small><strong>Make room<br/>for good ideas.</strong><p>A collection of things that feel right.</p><span className="sample-cta">Explore the collection ↗</span></div></>}
    {kind === 'music' && <><div className="sample-nav">SAVED TO YOUR LIBRARY <Heart size={12}/></div><div className="album-art"><Music2 size={45}/><Star size={25}/></div><div className="sample-copy"><small>YOUR DAILY SOUNDTRACK</small><strong>Soft mornings.</strong><p>A little less rush. A little more you.</p><span className="sample-cta">▶ &nbsp; Play something good</span></div></>}
  </div>;
}
