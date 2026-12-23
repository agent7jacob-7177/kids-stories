import Shared
import UIKit

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        return true
    }
}

/// Shows the shared Compose Multiplatform UI (`MainViewController()` in `:shared`) as the window's root
/// controller.
final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        guard let windowScene = scene as? UIWindowScene else { return }
        let window = UIWindow(windowScene: windowScene)
        window.rootViewController = MainViewControllerKt.MainViewController()
        window.makeKeyAndVisible()
        self.window = window
        // A story pack opened or AirDropped at launch is only held; settings asks a grown-up before it is used.
        for context in connectionOptions.urlContexts { hold(context.url) }
    }

    /// A story pack opened or AirDropped while the app runs.
    func scene(_ scene: UIScene, openURLContexts URLContexts: Set<UIOpenURLContext>) {
        for context in URLContexts { hold(context.url) }
    }

    private func hold(_ url: URL) {
        guard url.isFileURL else { return }
        FamilyPackOpenKt.receiveOpenedFamilyPack(url: url as NSURL)
    }
}
