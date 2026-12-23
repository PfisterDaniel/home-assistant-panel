// Zeichnet das Icon der Integration. Aufruf: swift icon.swift <Zielordner>
import AppKit
func c(_ h: Int, _ a: CGFloat = 1) -> NSColor { NSColor(srgbRed: CGFloat(h >> 16 & 255)/255, green: CGFloat(h >> 8 & 255)/255, blue: CGFloat(h & 255)/255, alpha: a) }
func rr(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, _ r: CGFloat) -> NSBezierPath { NSBezierPath(roundedRect: NSRect(x: x, y: y, width: w, height: h), xRadius: r, yRadius: r) }
func poly(_ p: [(CGFloat, CGFloat)]) -> NSBezierPath { let b = NSBezierPath(); for (i, q) in p.enumerated() { let n = NSPoint(x: q.0, y: q.1); if i == 0 { b.move(to: n) } else { b.line(to: n) } }; b.close(); return b }
func draw() { // Zeichenflaeche 512 x 512, Ursprung unten links
    NSGradient(starting: c(0x35C3FA), ending: c(0x0B74C4))!.draw(in: rr(0, 0, 512, 512, 104), angle: -60)
    c(0xFFFFFF).setFill(); rr(52, 52, 408, 408, 58).fill()
    NSGraphicsContext.saveGraphicsState(); rr(80, 80, 352, 352, 34).addClip()
    NSGradient(colors: [c(0xFF8A5C), c(0xFFC46B), c(0xFFE9B0)], atLocations: [0, 0.55, 1], colorSpace: .sRGB)!.draw(in: NSRect(x: 80, y: 80, width: 352, height: 352), angle: -90)
    c(0xFFFFFF, 0.35).setFill(); NSBezierPath(ovalIn: NSRect(x: 296, y: 290, width: 108, height: 108)).fill()
    c(0xFFF7DF).setFill(); NSBezierPath(ovalIn: NSRect(x: 312, y: 306, width: 76, height: 76)).fill()
    let back = NSBezierPath(); back.move(to: NSPoint(x: 60, y: 200)); back.curve(to: NSPoint(x: 450, y: 220), controlPoint1: NSPoint(x: 180, y: 300), controlPoint2: NSPoint(x: 330, y: 130)); back.line(to: NSPoint(x: 450, y: 60)); back.line(to: NSPoint(x: 60, y: 60)); back.close()
    c(0x2FA7A0).setFill(); back.fill()
    // Haus
    c(0x0E5E9C).setFill(); let roof = poly([(118, 232), (212, 326), (306, 232)]); roof.fill(); c(0x0E5E9C).setStroke(); roof.lineWidth = 22; roof.lineJoinStyle = .round; roof.stroke()
    c(0xFFFFFF).setFill(); rr(140, 100, 144, 146, 8).fill()
    c(0x0E5E9C).setFill(); poly([(130, 236), (212, 316), (294, 236)]).fill()
    c(0xFFB648).setFill(); rr(190, 158, 44, 52, 8).fill()
    let front = NSBezierPath(); front.move(to: NSPoint(x: 60, y: 118)); front.curve(to: NSPoint(x: 450, y: 170), controlPoint1: NSPoint(x: 200, y: 160), controlPoint2: NSPoint(x: 320, y: 90)); front.line(to: NSPoint(x: 450, y: 60)); front.line(to: NSPoint(x: 60, y: 60)); front.close()
    c(0x14786F).setFill(); front.fill()
    NSGraphicsContext.restoreGraphicsState()
}
for (name, size) in [("icon.png", 256), ("icon@2x.png", 512)] {
    let r = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: size, pixelsHigh: size, bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
    let g = NSGraphicsContext(bitmapImageRep: r)!; NSGraphicsContext.current = g; g.imageInterpolation = .high
    g.cgContext.scaleBy(x: CGFloat(size)/512, y: CGFloat(size)/512); draw(); g.flushGraphics()
    try! r.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: CommandLine.arguments[1] + "/" + name))
}
