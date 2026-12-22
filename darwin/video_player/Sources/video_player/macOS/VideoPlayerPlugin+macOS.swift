//
//  VideoPlayerPlugin+macOS.swift
//  video_player
//

#if os(macOS)
import AppKit
import FlutterMacOS
import Foundation

public class VideoPlayerPlugin: NSObject, FlutterPlugin, VideoPlayerHost {
    private let registrar: FlutterPluginRegistrar
    private var activePlayerOverlay: VideoPlayerOverlayView?

    init(registrar: FlutterPluginRegistrar) {
        self.registrar = registrar
        super.init()
    }

    public static func register(with registrar: FlutterPluginRegistrar) {
        let instance = VideoPlayerPlugin(registrar: registrar)
        VideoPlayerApi.register(instance)

        let viewFactory = VideoPlayerPlatformViewFactory(registrar: registrar)
        registrar.register(viewFactory, withId: "plugins.video/video_player_view")
    }

    var canPresent: Bool {
        resolveHostView() != nil
    }

    var hasActivePlayer: Bool {
        activePlayerOverlay != nil
    }

    func closePlayer(completion: @escaping () -> Void) {
        if let activePlayerOverlay = activePlayerOverlay {
            activePlayerOverlay.requestClose {
                completion()
            }
        } else {
            completion()
        }
    }

    func playVideo(configJson playerConfigJsonString: String, completion result: @escaping PlayBlock) {
        guard activePlayerOverlay == nil else {
            result(-1, -1, "PLAYER_ALREADY_ACTIVE", "A video player is already active")
            return
        }

        guard let hostView = resolveHostView() else {
            result(-1, -1, "NO_HOST_VIEW", "No host view available to display player")
            return
        }

        guard let json = convertStringToDictionary(text: playerConfigJsonString),
              let playerConfiguration = PlayerConfiguration.fromMap(map: json) else {
            result(-1, -1, "INVALID_ARGS", "Invalid player configuration")
            return
        }

        let resolvedConfiguration: PlayerConfiguration
        switch resolvePlaybackSource(for: playerConfiguration) {
        case .success(let configuration):
            resolvedConfiguration = configuration
        case .failure(let error):
            result(-1, -1, error.code, error.message)
            return
        }

        let overlayView = VideoPlayerOverlayView(configuration: resolvedConfiguration)
        activePlayerOverlay = overlayView

        overlayView.onPlaybackFinished = { [weak self] payload in
            result(payload.first ?? 0, payload.dropFirst().first ?? 0, nil, nil)
            self?.activePlayerOverlay = nil
        }

        overlayView.onPlaybackFailed = { [weak self] code, message in
            result(-1, -1, code, message)
            self?.activePlayerOverlay = nil
        }

        // Give keyboard focus back to Flutter, or its text fields and shortcuts stay dead.
        let hostWindow = hostView.window
        let previousResponder = hostWindow?.firstResponder
        overlayView.onDidDismiss = { [weak self, weak hostWindow, weak previousResponder] in
            self?.activePlayerOverlay = nil
            hostWindow?.makeFirstResponder(previousResponder)
        }

        overlayView.translatesAutoresizingMaskIntoConstraints = false
        hostView.addSubview(overlayView)
        NSLayoutConstraint.activate([
            overlayView.topAnchor.constraint(equalTo: hostView.topAnchor),
            overlayView.leadingAnchor.constraint(equalTo: hostView.leadingAnchor),
            overlayView.trailingAnchor.constraint(equalTo: hostView.trailingAnchor),
            overlayView.bottomAnchor.constraint(equalTo: hostView.bottomAnchor),
        ])

        overlayView.alphaValue = 0.0
        NSAnimationContext.runAnimationGroup { context in
            context.duration = 0.25
            overlayView.animator().alphaValue = 1.0
        }

        hostView.window?.makeFirstResponder(overlayView)

        // Playback starts last: an immediate failure has to find the callbacks in place.
        overlayView.start()
    }

    private func resolveHostView() -> NSView? {
        if let view = registrar.viewController?.view {
            return view
        }
        if let view = registrar.view {
            return view
        }
        return NSApp.keyWindow?.contentView ?? NSApp.mainWindow?.contentView
    }

    private func resolvePlaybackSource(
        for configuration: PlayerConfiguration
    ) -> Result<PlayerConfiguration, VideoSourceResolutionFailure> {
        var resolvedConfiguration = configuration

        if configuration.playVideoFromAsset {
            guard let assetPath = configuration.assetPath?.trimmingCharacters(in: .whitespacesAndNewlines),
                  !assetPath.isEmpty else {
                return .failure(VideoSourceResolutionFailure(code: "INVALID_ASSET", message: "Asset path is missing"))
            }

            let lookupKey = registrar.lookupKey(forAsset: assetPath)
            guard let assetFilePath = Bundle.main.path(forResource: lookupKey, ofType: nil) else {
                return .failure(VideoSourceResolutionFailure(code: "ASSET_NOT_FOUND", message: "Asset not found: \(assetPath)"))
            }

            resolvedConfiguration.url = URL(fileURLWithPath: assetFilePath).absoluteString
            return .success(resolvedConfiguration)
        }

        let trimmedUrl = configuration.url.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedUrl.isEmpty, let remoteURL = URL(string: trimmedUrl), remoteURL.isSecureRemote else {
            return .failure(VideoSourceResolutionFailure(code: "INVALID_URL", message: "Invalid video URL: only HTTPS is allowed"))
        }

        resolvedConfiguration.url = remoteURL.absoluteString
        return .success(resolvedConfiguration)
    }
}
#endif
