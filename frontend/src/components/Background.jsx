/** Soft drifting light behind the glass — gives the translucent surfaces something to refract. */
export default function Background() {
  return (
    <div className="bg" aria-hidden="true">
      <div className="orb o1" />
      <div className="orb o2" />
      <div className="orb o3" />
      <div className="bg-dots" />
      <div className="bg-noise" />
    </div>
  )
}
