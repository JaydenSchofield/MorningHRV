import SwiftUI

/// The traffic-light readiness display.
struct ReadinessIndicator: View {
    let readiness: Readiness
    var showLabel: Bool = true

    var body: some View {
        VStack(spacing: 16) {
            HStack(spacing: 16) {
                light(.green, color: .readinessGreen)
                light(.amber, color: .readinessAmber)
                light(.red, color: .readinessRed)
            }
            .padding(20)
            .background(
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .fill(.ultraThinMaterial)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 28, style: .continuous)
                    .stroke(.quaternary, lineWidth: 1)
            )

            if showLabel {
                Text(readiness.headline)
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(readiness.color)
                    .multilineTextAlignment(.center)
            }
        }
        .animation(.easeInOut(duration: 0.3), value: readiness)
    }

    private func light(_ value: Readiness, color: Color) -> some View {
        let active = readiness == value
        return Circle()
            .fill(color)
            .frame(width: 44, height: 44)
            .opacity(active ? 1 : 0.18)
            .shadow(color: active ? color.opacity(0.6) : .clear, radius: active ? 10 : 0)
            .scaleEffect(active ? 1.0 : 0.92)
    }
}

/// Compact inline dot + label, for list rows.
struct ReadinessChip: View {
    let readiness: Readiness
    var body: some View {
        HStack(spacing: 6) {
            Circle()
                .fill(readiness.color)
                .frame(width: 10, height: 10)
            Text(readiness.shortLabel)
                .font(.subheadline)
                .foregroundStyle(readiness.color)
        }
    }
}

#Preview {
    VStack(spacing: 40) {
        ReadinessIndicator(readiness: .green)
        ReadinessIndicator(readiness: .amber)
        ReadinessIndicator(readiness: .red)
    }
    .padding()
}
