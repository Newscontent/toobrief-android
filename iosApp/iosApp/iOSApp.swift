import SwiftUI

@main
struct iOSApp: App {
    @State private var deepLinkArticleId: String?

    var body: some Scene {
        WindowGroup {
            ContentView(articleId: deepLinkArticleId)
                .onOpenURL { url in
                    deepLinkArticleId = Self.articleId(from: url)
                }
        }
    }

    static func articleId(from url: URL) -> String? {
        let parts = url.path.split(separator: "/").map(String.init)
        if parts.count >= 2 && (parts[0] == "a" || parts[0] == "story") {
            return parts[1]
        }
        if url.host == "a" || url.host == "story" {
            return url.pathComponents.dropFirst().first
        }
        return nil
    }
}
