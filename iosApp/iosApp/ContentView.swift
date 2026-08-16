import UIKit
import SwiftUI
import Shared

struct ComposeView: UIViewControllerRepresentable {
    var articleId: String?

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(deepLinkArticleId: articleId)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var articleId: String?

    var body: some View {
        ComposeView(articleId: articleId)
            .id(articleId ?? "home")
            .ignoresSafeArea(.all)
    }
}
